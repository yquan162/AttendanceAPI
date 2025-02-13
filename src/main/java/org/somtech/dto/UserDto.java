package org.somtech.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "User data transfer object")
public class UserDto {

    @Schema(
            description = "Unique user ID",
            example = "123",
            accessMode = Schema.AccessMode.READ_ONLY
    )
    private Long id;

    @Schema(
            description = "Unique username",
            example = "john.doe",
            minLength = 4,
            maxLength = 20,
            pattern = "^[a-zA-Z0-9_\\-.]{4,20}$"
    )
    private String username;

    @Schema(
            description = "User role in the system",
            example = "ROLE_ADMIN",
            allowableValues = {"ROLE_USER", "ROLE_ADMIN", "ROLE_SYSADMIN"},
            accessMode = Schema.AccessMode.READ_ONLY
    )
    private String role;

    public UserDto() {
    }

    public UserDto(Long id, String username, String role) {
        this.id = id;
        this.username = username;
        this.role = role;
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getRole() {
        return role;
    }
}
