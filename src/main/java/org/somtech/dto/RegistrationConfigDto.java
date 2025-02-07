package org.somtech.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Registration configuration parameters")
public class RegistrationConfigDto {
    @Schema(
            description = "Registration enabled status",
            example = "true",
            requiredMode = Schema.RequiredMode.REQUIRED
    )
    private boolean enabled;

    public RegistrationConfigDto() {}

    public RegistrationConfigDto(boolean enabled) {
        this.enabled = enabled;
    }

    // Getters and setters
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
}