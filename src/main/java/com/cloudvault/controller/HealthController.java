package com.cloudvault.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@Tag(
        name = "System Health",
        description = "CLOUDVAULT application health monitoring"
)
public class HealthController {

    @GetMapping("/api/health")
    @Operation(
            summary = "Check application health",
            description = "Returns the current operational status of the CLOUDVAULT backend. No authentication required."
    )
    @SecurityRequirements
    @ApiResponse(
            responseCode = "200",
            description = "Application is running successfully"
    )
    public Map<String, String> healthCheck() {

        return Map.of(
                "application", "CLOUDVAULT",
                "status", "UP",
                "message", "CloudVault backend is running successfully"
        );
    }
}