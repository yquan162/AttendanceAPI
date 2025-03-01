package org.somtech.model.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import org.somtech.validation.ValidPassword;

public class ChangePasswordRequest {
    @Schema(description = "Current password", example = "oldPassword123")
    @NotBlank
    private String currentPassword;

    @Schema(description = "New password", example = "newSecurePassword456")
    @NotBlank
    @ValidPassword
    private String newPassword;

    @Schema(description = "TOTP code", example = "123456")
    @NotBlank
    private String totpCode;

    // Getters and Setters
    public String getCurrentPassword() {
        return currentPassword;
    }

    public void setCurrentPassword(String currentPassword) {
        this.currentPassword = currentPassword;
    }

    public String getNewPassword() {
        return newPassword;
    }

    public void setNewPassword(String newPassword) {
        this.newPassword = newPassword;
    }

    public String getTotpCode() {
        return totpCode;
    }

    public void setTotpCode(String totpCode) {
        this.totpCode = totpCode;
    }
}