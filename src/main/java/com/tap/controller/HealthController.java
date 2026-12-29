package com.tap.controller;

import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@Tag(name = "Health", description = "Public liveness probe")
public class HealthController {

    @Value("${app.frontend.url:http://localhost:5173}")
    private String frontendUrl;

    @Hidden
    @GetMapping("/")
    @SecurityRequirements
    public ResponseEntity<Map<String, String>> root() {
        return ResponseEntity.ok(Map.of(
                "service", "Enterprise Multi-Tenant SaaS POS API",
                "status", "UP",
                "frontendApp", frontendUrl,
                "swaggerUi", "/swagger-ui.html",
                "health", "/health"
        ));
    }

    @GetMapping("/health")
    @SecurityRequirements
    @Operation(summary = "Service health check -- Access: Public", description = "Returns UP without querying DB or requiring JWT")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "UP"));
    }
}
