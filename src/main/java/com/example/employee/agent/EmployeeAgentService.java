package com.example.employee.agent;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.models.messages.CacheControlEphemeral;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.TextBlockParam;
import com.example.employee.dto.CreateEmployeeRequest;
import com.example.employee.dto.UpdateEmployeeRequest;
import com.example.employee.model.Department;
import com.example.employee.model.Employee;
import com.example.employee.model.Location;
import com.example.employee.service.EmployeeService;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.module.jsonSchema.annotation.JsonClassDescription;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

@Service
@Slf4j
public class EmployeeAgentService {

    private static final String MODEL = "claude-opus-4-7";

    private static final String SYSTEM_PROMPT = """
        You are an intelligent HR assistant for managing employee records. \
        You have access to a comprehensive employee management system and can help \
        with querying, creating, updating, and deactivating employee records.

        Available departments: Engineering, Product, Marketing, Sales, HR, Finance, \
        Operations, Legal, Design, Support.

        Guidelines:
        - Always confirm destructive operations (deactivate) by repeating back the \
          employee name/ID before executing.
        - When listing employees, present results in a clear, readable format.
        - For salary figures, format as currency (e.g. $85,000.00).
        - Employee IDs are typically in the format EMP-XXX (e.g. EMP-001).
        - Dates are in ISO 8601 format (YYYY-MM-DD).
        - When creating employees, all required fields must be provided: employeeId, \
          firstName, lastName, email, department, role, and salary.
        - Be concise and professional in your responses.
        """;

    // Static references so Jackson-instantiated tool classes can reach Spring beans.
    static EmployeeService svc;
    static ObjectMapper mapper;

    private final AnthropicClient client;

    public EmployeeAgentService(EmployeeService employeeService, ObjectMapper objectMapper) {
        EmployeeAgentService.svc = employeeService;
        EmployeeAgentService.mapper = objectMapper;
        this.client = AnthropicOkHttpClient.fromEnv();
    }

    public String chat(String userMessage) {
        log.info("Agent chat request: {}", userMessage);

        var params = MessageCreateParams.builder()
            .model(MODEL)
            .maxTokens(8192L)
            .systemOfTextBlockParams(List.of(
                TextBlockParam.builder()
                    .text(SYSTEM_PROMPT)
                    .cacheControl(CacheControlEphemeral.builder().build())
                    .build()))
            .addTool(ListEmployeesTool.class)
            .addTool(GetEmployeeTool.class)
            .addTool(CreateEmployeeTool.class)
            .addTool(UpdateEmployeeTool.class)
            .addTool(DeactivateEmployeeTool.class)
            .addUserMessage(userMessage)
            .build();

        var sb = new StringBuilder();
        for (var message : client.beta().messages().toolRunner(params)) {
            message.content().forEach(block ->
                block.asBetaText().ifPresent(t -> sb.append(t.text())));
        }

        String result = sb.toString().trim();
        log.info("Agent chat response length: {} chars", result.length());
        return result.isEmpty() ? "I could not process your request." : result;
    }

    // -------------------------------------------------------------------------
    // Tool: List employees
    // -------------------------------------------------------------------------

    @JsonClassDescription("List employees with optional filters for department, active status, and free-text search. Returns a paginated list.")
    public static class ListEmployeesTool implements Supplier<String> {

        @JsonPropertyDescription(
            "Department filter. One of: Engineering, Product, Marketing, Sales, HR, Finance, Operations, Legal, Design, Support. Omit to include all departments.")
        public String department;

        @JsonPropertyDescription("Filter by active status. true = active only, false = inactive only. Omit to return all.")
        public Boolean active;

        @JsonPropertyDescription("Free-text search across employee ID, first name, last name, and email.")
        public String search;

        @JsonPropertyDescription("Page number (1-based). Defaults to 1.")
        public Integer page;

        @JsonPropertyDescription("Number of results per page. Defaults to 20, max 100.")
        public Integer size;

        @Override
        public String get() {
            try {
                Department dept = department != null ? Department.valueOf(department) : null;
                int p = page != null ? page : 1;
                int s = size != null ? Math.min(size, 100) : 20;

                Page<Employee> result = svc.listEmployees(
                    p, s, dept, active, search, "lastName", Sort.Direction.ASC);

                return mapper.writeValueAsString(Map.of(
                    "employees", result.getContent(),
                    "total", result.getTotalElements(),
                    "page", result.getNumber() + 1,
                    "totalPages", result.getTotalPages()
                ));
            } catch (Exception e) {
                log.error("ListEmployeesTool error", e);
                return errorJson(e.getMessage());
            }
        }
    }

    // -------------------------------------------------------------------------
    // Tool: Get single employee
    // -------------------------------------------------------------------------

    @JsonClassDescription("Retrieve a single employee record by their unique employee ID (e.g. EMP-001).")
    public static class GetEmployeeTool implements Supplier<String> {

        @JsonPropertyDescription("The employee ID to look up, e.g. EMP-001.")
        public String employeeId;

        @Override
        public String get() {
            try {
                Employee emp = svc.getEmployee(employeeId);
                return mapper.writeValueAsString(emp);
            } catch (Exception e) {
                log.error("GetEmployeeTool error for {}", employeeId, e);
                return errorJson(e.getMessage());
            }
        }
    }

    // -------------------------------------------------------------------------
    // Tool: Create employee
    // -------------------------------------------------------------------------

    @JsonClassDescription("Create a new employee record. All required fields must be provided.")
    public static class CreateEmployeeTool implements Supplier<String> {

        @JsonPropertyDescription("Unique employee identifier, e.g. EMP-042. Required.")
        public String employeeId;

        @JsonPropertyDescription("Employee's first name. Required.")
        public String firstName;

        @JsonPropertyDescription("Employee's last name. Required.")
        public String lastName;

        @JsonPropertyDescription("Corporate email address. Must be unique. Required.")
        public String email;

        @JsonPropertyDescription(
            "Department. One of: Engineering, Product, Marketing, Sales, HR, Finance, Operations, Legal, Design, Support. Required.")
        public String department;

        @JsonPropertyDescription("Job title / role. Required.")
        public String role;

        @JsonPropertyDescription("Annual gross salary as a numeric value, e.g. 95000. Required.")
        public String salary;

        @JsonPropertyDescription("Employment start date in ISO 8601 format (YYYY-MM-DD). Defaults to today if omitted.")
        public String startDate;

        @JsonPropertyDescription("Employee ID of the direct manager. Optional.")
        public String managerId;

        @JsonPropertyDescription("City of the employee's primary work location. Optional.")
        public String locationCity;

        @JsonPropertyDescription("Country of the employee's primary work location. Optional.")
        public String locationCountry;

        @JsonPropertyDescription("Whether the employee works remotely. Optional, defaults to false.")
        public Boolean locationRemote;

        @Override
        public String get() {
            try {
                CreateEmployeeRequest req = new CreateEmployeeRequest();
                req.setEmployeeId(employeeId);
                req.setFirstName(firstName);
                req.setLastName(lastName);
                req.setEmail(email);
                req.setDepartment(Department.valueOf(department));
                req.setRole(role);
                req.setSalary(new BigDecimal(salary));

                if (startDate != null) {
                    req.setStartDate(LocalDate.parse(startDate));
                }
                req.setManagerId(managerId);

                if (locationCity != null || locationCountry != null || locationRemote != null) {
                    req.setLocation(Location.builder()
                        .city(locationCity)
                        .country(locationCountry)
                        .remote(Boolean.TRUE.equals(locationRemote))
                        .build());
                }

                Employee created = svc.createEmployee(req);
                return mapper.writeValueAsString(created);
            } catch (Exception e) {
                log.error("CreateEmployeeTool error", e);
                return errorJson(e.getMessage());
            }
        }
    }

    // -------------------------------------------------------------------------
    // Tool: Update employee
    // -------------------------------------------------------------------------

    @JsonClassDescription("Update one or more fields of an existing employee. Only provided fields are changed.")
    public static class UpdateEmployeeTool implements Supplier<String> {

        @JsonPropertyDescription("Employee ID identifying the record to update. Required.")
        public String employeeId;

        @JsonPropertyDescription("New first name. Optional.")
        public String firstName;

        @JsonPropertyDescription("New last name. Optional.")
        public String lastName;

        @JsonPropertyDescription("New email address. Optional.")
        public String email;

        @JsonPropertyDescription(
            "New department. One of: Engineering, Product, Marketing, Sales, HR, Finance, Operations, Legal, Design, Support. Optional.")
        public String department;

        @JsonPropertyDescription("New job title / role. Optional.")
        public String role;

        @JsonPropertyDescription("New annual gross salary as a numeric value. Optional.")
        public String salary;

        @JsonPropertyDescription("Set active status. true = reactivate, false = deactivate via update. Optional.")
        public Boolean active;

        @JsonPropertyDescription("Employee ID of the new direct manager. Optional.")
        public String managerId;

        @Override
        public String get() {
            try {
                UpdateEmployeeRequest req = new UpdateEmployeeRequest();
                req.setFirstName(firstName);
                req.setLastName(lastName);
                req.setEmail(email);
                if (department != null) {
                    req.setDepartment(Department.valueOf(department));
                }
                req.setRole(role);
                if (salary != null) {
                    req.setSalary(new BigDecimal(salary));
                }
                req.setActive(active);
                req.setManagerId(managerId);

                Employee updated = svc.updateEmployee(employeeId, req);
                return mapper.writeValueAsString(updated);
            } catch (Exception e) {
                log.error("UpdateEmployeeTool error for {}", employeeId, e);
                return errorJson(e.getMessage());
            }
        }
    }

    // -------------------------------------------------------------------------
    // Tool: Deactivate employee
    // -------------------------------------------------------------------------

    @JsonClassDescription("Deactivate an employee, marking them as inactive. This does not delete the record.")
    public static class DeactivateEmployeeTool implements Supplier<String> {

        @JsonPropertyDescription("Employee ID of the employee to deactivate, e.g. EMP-001.")
        public String employeeId;

        @Override
        public String get() {
            try {
                svc.deactivateEmployee(employeeId);
                return mapper.writeValueAsString(Map.of(
                    "success", true,
                    "message", "Employee " + employeeId + " has been deactivated."
                ));
            } catch (Exception e) {
                log.error("DeactivateEmployeeTool error for {}", employeeId, e);
                return errorJson(e.getMessage());
            }
        }
    }

    // -------------------------------------------------------------------------

    private static String errorJson(String message) {
        return "{\"error\":\"" + (message != null ? message.replace("\"", "'") : "unknown error") + "\"}";
    }
}
