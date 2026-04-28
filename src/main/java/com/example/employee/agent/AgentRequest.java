package com.example.employee.agent;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class AgentRequest {

    @NotBlank(message = "message must not be blank")
    private String message;
}
