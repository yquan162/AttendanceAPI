package org.somtech.model.request;

import jakarta.validation.constraints.NotBlank;
import org.somtech.validation.ValidPassword;

public class PasswordResetRequest {
    @NotBlank(message = "Password cannot be blank")
    @ValidPassword
    private String newPassword;

    // Getters and setters
    public String getNewPassword() {
        return newPassword;
    }

    public void setNewPassword(String newPassword) {
        this.newPassword = newPassword;
    }
}