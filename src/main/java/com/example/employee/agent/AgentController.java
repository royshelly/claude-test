package com.example.employee.agent;

import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/agent")
@Slf4j
public class AgentController {

    private final EmployeeAgentService agentService;

    public AgentController(EmployeeAgentService agentService) {
        this.agentService = agentService;
    }

    @PostMapping("/chat")
    public ResponseEntity<AgentResponse> chat(@RequestBody @Valid AgentRequest request) {
        try {
            String response = agentService.chat(request.getMessage());
            return ResponseEntity.ok(new AgentResponse(true, response));
        } catch (Exception e) {
            log.error("Agent chat error", e);
            return ResponseEntity.internalServerError()
                .body(new AgentResponse(false, "Agent error: " + e.getMessage()));
        }
    }
}
