package org.somtech.model.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record TotpVerificationRequest(
        @NotBlank
        @Schema(description = "TOTP code")
        String code
) {
}
