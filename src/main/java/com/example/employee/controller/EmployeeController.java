package com.example.employee.controller;

import com.example.employee.dto.ApiResponse;
import com.example.employee.dto.CreateEmployeeRequest;
import com.example.employee.dto.EmployeeResponse;
import com.example.employee.dto.PagedResponse;
import com.example.employee.dto.UpdateEmployeeRequest;
import com.example.employee.model.Department;
import com.example.employee.model.Employee;
import com.example.employee.service.EmployeeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/employees")
@RequiredArgsConstructor
public class EmployeeController {

    private final EmployeeService employeeService;

    @GetMapping
    public ResponseEntity<PagedResponse<EmployeeResponse>> listEmployees(
        @RequestParam(defaultValue = "1")    int page,
        @RequestParam(defaultValue = "20")   int limit,
        @RequestParam(required = false)      Department department,
        @RequestParam(required = false)      Boolean isActive,
        @RequestParam(required = false)      String search,
        @RequestParam(defaultValue = "createdAt") String sortBy,
        @RequestParam(defaultValue = "desc") String sortOrder
    ) {
        Sort.Direction direction = "asc".equalsIgnoreCase(sortOrder)
            ? Sort.Direction.ASC : Sort.Direction.DESC;

        Page<Employee> result = employeeService.listEmployees(
            page, limit, department, isActive, search, sortBy, direction);

        List<EmployeeResponse> employees = result.getContent().stream()
            .map(EmployeeResponse::from)
            .toList();

        return ResponseEntity.ok(PagedResponse.<EmployeeResponse>builder()
            .success(true)
            .data(employees)
            .pagination(PagedResponse.PaginationInfo.builder()
                .page(page)
                .limit(limit)
                .total(result.getTotalElements())
                .totalPages(result.getTotalPages())
                .build())
            .build());
    }

    @GetMapping("/{employeeId}")
    public ResponseEntity<ApiResponse<EmployeeResponse>> getEmployee(
        @PathVariable String employeeId
    ) {
        Employee employee = employeeService.getEmployee(employeeId);
        return ResponseEntity.ok(ApiResponse.ok(EmployeeResponse.from(employee)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<EmployeeResponse>> createEmployee(
        @Valid @RequestBody CreateEmployeeRequest request
    ) {
        Employee employee = employeeService.createEmployee(request);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.ok(EmployeeResponse.from(employee)));
    }

    @PatchMapping("/{employeeId}")
    public ResponseEntity<ApiResponse<EmployeeResponse>> updateEmployee(
        @PathVariable String employeeId,
        @Valid @RequestBody UpdateEmployeeRequest request
    ) {
        Employee employee = employeeService.updateEmployee(employeeId, request);
        return ResponseEntity.ok(ApiResponse.ok(EmployeeResponse.from(employee)));
    }

    @DeleteMapping("/{employeeId}")
    public ResponseEntity<ApiResponse<Void>> deactivateEmployee(
        @PathVariable String employeeId
    ) {
        employeeService.deactivateEmployee(employeeId);
        return ResponseEntity.ok(ApiResponse.ok(null));
    }
}
