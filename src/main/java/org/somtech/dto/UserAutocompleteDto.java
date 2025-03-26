package org.somtech.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "User autocomplete search result")
public class UserAutocompleteDto {
    @Schema(description = "User ID", example = "42")
    private Long id;

    @Schema(description = "Username", example = "john.doe")
    private String username;

    @Schema(description = "User's real name", example = "John Doe")
    private String realName;

    @Schema(description = "User's email", example = "john.doe@example.com")
    private String email;

    @Schema(description = "User's role", example = "ROLE_USER")
    private String role;

    // Constructor
    public UserAutocompleteDto(Long id, String username, String realName, String email, String role) {
        this.id = id;
        this.username = username;
        this.realName = realName;
        this.email = email;
        this.role = role;
    }

    // Getters and setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getRealName() { return realName; }
    public void setRealName(String realName) { this.realName = realName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
}