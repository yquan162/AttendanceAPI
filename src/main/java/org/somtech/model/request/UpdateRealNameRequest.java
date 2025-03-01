package org.somtech.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class UpdateRealNameRequest {
    @NotBlank(message = "Real name cannot be blank")
    @Size(max = 255, message = "Real name cannot exceed 255 characters")
    private String realName;

    // Getters and setters
    public String getRealName() {
        return realName;
    }

    public void setRealName(String realName) {
        this.realName = realName;
    }
}