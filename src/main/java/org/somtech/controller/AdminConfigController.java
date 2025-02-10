package org.somtech.controller;

import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.somtech.config.RegistrationConfig;
import org.somtech.dto.RegistrationConfigDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(
        name = "Admin Configuration",
        description = "Toggle API endpoint options"
)
@RequestMapping("/api/admin/config")
@PreAuthorize("hasAnyRole('ADMIN', 'SYSADMIN')")
public class AdminConfigController {

    private final RegistrationConfig registrationConfig;

    @Autowired
    public AdminConfigController(RegistrationConfig registrationConfig) {
        this.registrationConfig = registrationConfig;
    }

    @PutMapping("/registration")
    @Operation(
            summary = "Update registration status",
            description = "Enable/disable user registration",
            tags = {"Admin Configuration"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Status updated",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = RegistrationConfigDto.class),
                            examples = @ExampleObject(value = "{\"enabled\":false}")
                    )
            ),
            @ApiResponse(responseCode = "400",
                    description = "Invalid request format",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Invalid request format\", \"message\": null}"
                            )
                    )
            ),
            @ApiResponse(responseCode = "403",
                    description = "Forbidden",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Forbidden\", \"message\": null}"
                            )
                    )
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<RegistrationConfigDto> updateRegistrationStatus(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "Registration config",
                    required = true,
                    content = @Content(
                            schema = @Schema(implementation = RegistrationConfigDto.class),
                            examples = @ExampleObject(
                                    value = "{\"enabled\": true}"
                            )
                    )
            )
            @RequestBody @Valid RegistrationConfigDto configDto
    ) {
        registrationConfig.setEnabled(configDto.isEnabled());
        return ResponseEntity.ok(new RegistrationConfigDto(registrationConfig.isEnabled()));
    }

    @GetMapping("/registration")
    @Operation(
            summary = "Get registration status",
            description = "Retrieves the current status of user registration functionality",
            tags = {"Admin Configuration"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Successfully retrieved registration status",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = RegistrationConfigDto.class),
                            examples = @ExampleObject(
                                    value = "{\"enabled\": true}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Missing or invalid authentication token",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Unauthorized\", \"message\": \"Full authentication is required to access this resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "Forbidden - Insufficient privileges",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Forbidden\", \"message\": \"Access Denied\"}"
                            )
                    )
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<RegistrationConfigDto> getRegistrationStatus() {
        return ResponseEntity.ok(new RegistrationConfigDto(registrationConfig.isEnabled()));
    }
}