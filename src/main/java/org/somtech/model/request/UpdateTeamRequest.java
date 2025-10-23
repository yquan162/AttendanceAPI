package org.somtech.model.request;

import jakarta.validation.constraints.Size;

/**
 * Request DTO for updating a team
 */
public record UpdateTeamRequest(
        @Size(max = 255, message = "Team name must not exceed 255 characters")
        String name,

        @Size(max = 5000, message = "Description must not exceed 5000 characters")
        String description
) {}
