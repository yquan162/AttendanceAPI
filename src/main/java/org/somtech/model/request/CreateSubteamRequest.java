package org.somtech.model.request;

import jakarta.validation.constraints.NotBlank;

public record CreateSubteamRequest(
        @NotBlank(message = "Subteam name is required")
        String name,

        String description
) {
}
