package org.somtech.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request DTO for creating a subteam
 */
public record CreateSubteamRequest(
        @NotBlank(message = "Subteam name is required")
        @Size(max = 255, message = "Subteam name must not exceed 255 characters")
        String name,

        @Size(max = 5000, message = "Description must not exceed 5000 characters")
        String description,

        @NotNull(message = "Team ID is required")
        Long teamId
) {}
