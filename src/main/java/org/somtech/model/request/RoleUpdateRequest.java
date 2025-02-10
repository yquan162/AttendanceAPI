package org.somtech.model.request;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Request body for updating user roles")
public class RoleUpdateRequest {
    @Schema(
            description = "New role for the user",
            example = "ADMIN",
            allowableValues = {"USER", "ADMIN"}
    )
    private String newRole;

    public RoleUpdateRequest() {
    }

    public RoleUpdateRequest(String newRole) {
        this.newRole = newRole;
    }

    public String getNewRole() {
        return newRole;
    }

    public void setNewRole(String newRole) {
        this.newRole = newRole;
    }
}
