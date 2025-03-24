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
import org.somtech.repository.RegistrationConfigRepository;
import org.somtech.security.RequiresAccessLevel;
import org.somtech.security.service.CacheService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

@RestController
@Tag(
        name = "Admin Configuration",
        description = "Toggle API endpoint options"
)
@RequestMapping("/api/admin/config")
@RequiresAccessLevel({0, 1})
public class AdminConfigController {

    private final RegistrationConfigRepository configRepository;
    private final CacheService cacheService;

    @Autowired
    public AdminConfigController(
            RegistrationConfigRepository configRepository,
            CacheService cacheService) {
        this.configRepository = configRepository;
        this.cacheService = cacheService;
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
            @RequestBody @Valid RegistrationConfigDto configDto,
            @AuthenticationPrincipal UserDetails userDetails) {

        RegistrationConfig config = configRepository.findById(1L)
                .orElseGet(() -> {
                    RegistrationConfig newConfig = new RegistrationConfig();
                    newConfig.setEnabled(configDto.isEnabled());
                    return configRepository.save(newConfig);
                });

        // Update logic
        config.setEnabled(configDto.isEnabled());
        config.setLastModifiedBy(userDetails.getUsername());
        config.setLastModifiedTime(System.currentTimeMillis());
        config.setModifiedAt(LocalDateTime.now(ZoneOffset.UTC));

        RegistrationConfig updated = configRepository.save(config);

        // Clear the registration config cache
        cacheService.clearCache("registrationConfig");

        return ResponseEntity.ok(new RegistrationConfigDto(updated.isEnabled()));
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
    @Cacheable(value = "registrationConfig", key = "'status'")
    public ResponseEntity<RegistrationConfigDto> getRegistrationStatus() {
        RegistrationConfig config = configRepository.findById(1L)
                .orElse(new RegistrationConfig()); // Return default if not found
        return ResponseEntity.ok(new RegistrationConfigDto(config.isEnabled()));
    }
}