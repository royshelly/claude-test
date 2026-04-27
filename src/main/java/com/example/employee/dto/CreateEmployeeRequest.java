package com.example.employee.dto;

import com.example.employee.model.Department;
import com.example.employee.model.Location;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

@Data
public class CreateEmployeeRequest {

    @NotBlank
    @Size(max = 50)
    private String employeeId;

    @NotBlank
    @Size(min = 1, max = 100)
    private String firstName;

    @NotBlank
    @Size(min = 1, max = 100)
    private String lastName;

    @NotBlank
    @Email
    private String email;

    @NotNull
    private Department department;

    @NotBlank
    @Size(max = 150)
    private String role;

    @NotNull
    @DecimalMin("0")
    private BigDecimal salary;

    private LocalDate startDate;
    private String managerId;
    private Location location;
    private Map<String, String> metadata;
}
