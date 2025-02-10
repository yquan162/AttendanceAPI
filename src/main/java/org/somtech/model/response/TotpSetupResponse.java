package org.somtech.model.response;

import io.swagger.v3.oas.annotations.media.Schema;

public record TotpSetupResponse(
        @Schema(description = "TOTP setup secret")
        String secret,

        @Schema(description = "Base64 encoded QR code image data")
        String qrCodeImage,

        @Schema(description = "OTPAuth URI for manual entry")
        String otpAuthUri
) {}