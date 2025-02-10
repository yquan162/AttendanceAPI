package org.somtech.model.request;

import io.swagger.v3.oas.annotations.media.Schema;

public class AuthRequest {
    @Schema(example = "admin", description = "Username for login")
    private String username;

    @Schema(example = "password", description = "Password for login")
    private String password;

    public AuthRequest() {
    }

    public AuthRequest(String username, String password) {
        this.username = username;
        this.password = password;
    }

    // getters, setters
    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
