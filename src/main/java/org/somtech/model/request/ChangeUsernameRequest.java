package org.somtech.model.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public class ChangeUsernameRequest {
    @Schema(description = "Current password", example = "oldPassword123")
    @NotBlank
    private String currentPassword;

    @Schema(description = "New username", example = "new_user")
    @NotBlank
    private String newUsername;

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

    public String getNewUsername() {
        return newUsername;
    }

    public void setNewUsername(String newUsername) {
        this.newUsername = newUsername;
    }

    public String getTotpCode() {
        return totpCode;
    }

    public void setTotpCode(String totpCode) {
        this.totpCode = totpCode;
    }
}