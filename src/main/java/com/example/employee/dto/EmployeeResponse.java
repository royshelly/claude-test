package com.example.employee.dto;

import com.example.employee.model.Department;
import com.example.employee.model.Employee;
import com.example.employee.model.Location;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

@Data
@Builder
public class EmployeeResponse {

    private String employeeId;
    private String firstName;
    private String lastName;
    private String fullName;
    private String email;
    private Department department;
    private String role;
    private BigDecimal salary;
    private LocalDate startDate;
    private boolean isActive;
    private String managerId;
    private Location location;
    private Map<String, String> metadata;
    private Instant createdAt;
    private Instant updatedAt;

    public static EmployeeResponse from(Employee e) {
        return EmployeeResponse.builder()
            .employeeId(e.getEmployeeId())
            .firstName(e.getFirstName())
            .lastName(e.getLastName())
            .fullName(e.getFirstName() + " " + e.getLastName())
            .email(e.getEmail())
            .department(e.getDepartment())
            .role(e.getRole())
            .salary(e.getSalary())
            .startDate(e.getStartDate())
            .isActive(e.isActive())
            .managerId(e.getManagerId())
            .location(e.getLocation())
            .metadata(e.getMetadata())
            .createdAt(e.getCreatedAt())
            .updatedAt(e.getUpdatedAt())
            .build();
    }
}
