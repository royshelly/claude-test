package com.example.employee;

import com.example.employee.dto.CreateEmployeeRequest;
import com.example.employee.dto.UpdateEmployeeRequest;
import com.example.employee.model.Department;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class EmployeeControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    private CreateEmployeeRequest validRequest;

    @BeforeEach
    void setUp() {
        validRequest = new CreateEmployeeRequest();
        validRequest.setEmployeeId("EMP-TEST-" + System.currentTimeMillis());
        validRequest.setFirstName("Jane");
        validRequest.setLastName("Smith");
        validRequest.setEmail("jane.smith." + System.currentTimeMillis() + "@example.com");
        validRequest.setDepartment(Department.Engineering);
        validRequest.setRole("Software Engineer");
        validRequest.setSalary(new BigDecimal("95000"));
        validRequest.setStartDate(LocalDate.now());
    }

    @Test
    void listEmployees_returnsPagedResponse() throws Exception {
        mockMvc.perform(get("/api/v1/employees"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.pagination").exists())
            .andExpect(jsonPath("$.pagination.page").value(1));
    }

    @Test
    void createEmployee_withValidData_returns201() throws Exception {
        mockMvc.perform(post("/api/v1/employees")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(validRequest)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.data.employeeId").value(validRequest.getEmployeeId()))
            .andExpect(jsonPath("$.data.fullName").value("Jane Smith"))
            .andExpect(jsonPath("$.data.isActive").value(true));
    }

    @Test
    void createEmployee_withMissingRequiredFields_returns400() throws Exception {
        CreateEmployeeRequest bad = new CreateEmployeeRequest();
        bad.setEmployeeId("EMP-BAD");

        mockMvc.perform(post("/api/v1/employees")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(bad)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
            .andExpect(jsonPath("$.error.fields").exists());
    }

    @Test
    void getEmployee_existingId_returnsEmployee() throws Exception {
        // Create first
        mockMvc.perform(post("/api/v1/employees")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(validRequest)))
            .andExpect(status().isCreated());

        // Then fetch
        mockMvc.perform(get("/api/v1/employees/" + validRequest.getEmployeeId()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.employeeId").value(validRequest.getEmployeeId()));
    }

    @Test
    void getEmployee_notFound_returns404() throws Exception {
        mockMvc.perform(get("/api/v1/employees/NON-EXISTENT-ID"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.error.code").value("EMPLOYEE_NOT_FOUND"));
    }

    @Test
    void createEmployee_duplicate_returns409() throws Exception {
        // Create once
        mockMvc.perform(post("/api/v1/employees")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(validRequest)))
            .andExpect(status().isCreated());

        // Create again with same employeeId
        mockMvc.perform(post("/api/v1/employees")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(validRequest)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error.code").value("DUPLICATE_EMPLOYEE"));
    }

    @Test
    void updateEmployee_validPatch_returns200() throws Exception {
        // Create first
        mockMvc.perform(post("/api/v1/employees")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(validRequest)))
            .andExpect(status().isCreated());

        // Update role
        UpdateEmployeeRequest update = new UpdateEmployeeRequest();
        update.setRole("Senior Software Engineer");

        mockMvc.perform(patch("/api/v1/employees/" + validRequest.getEmployeeId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(update)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.role").value("Senior Software Engineer"));
    }

    @Test
    void deactivateEmployee_existing_returns200() throws Exception {
        // Create first
        mockMvc.perform(post("/api/v1/employees")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(validRequest)))
            .andExpect(status().isCreated());

        // Deactivate
        mockMvc.perform(delete("/api/v1/employees/" + validRequest.getEmployeeId()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true));

        // Verify deactivated
        mockMvc.perform(get("/api/v1/employees/" + validRequest.getEmployeeId()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.isActive").value(false));
    }
}
