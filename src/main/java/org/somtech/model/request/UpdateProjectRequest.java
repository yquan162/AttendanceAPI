package org.somtech.model.request;

import jakarta.validation.constraints.Size;

/**
 * Request DTO for updating a project
 */
public record UpdateProjectRequest(
        @Size(max = 255, message = "Project name must not exceed 255 characters")
        String name,

        @Size(max = 5000, message = "Description must not exceed 5000 characters")
        String description
) {}
