package com.example.employee.dto;

import com.example.employee.model.Department;
import com.example.employee.model.Location;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Map;

@Data
public class UpdateEmployeeRequest {

    @Size(min = 1, max = 100)
    private String firstName;

    @Size(min = 1, max = 100)
    private String lastName;

    @Email
    private String email;

    private Department department;

    @Size(max = 150)
    private String role;

    @DecimalMin("0")
    private BigDecimal salary;

    private Boolean active;
    private String managerId;
    private Location location;
    private Map<String, String> metadata;
}
