package org.somtech.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request DTO for creating a team
 */
public record CreateTeamRequest(
        @NotBlank(message = "Team name is required")
        @Size(max = 255, message = "Team name must not exceed 255 characters")
        String name,

        @Size(max = 5000, message = "Description must not exceed 5000 characters")
        String description,

        // Optional - team can exist without a project
        Long projectId
) {}
