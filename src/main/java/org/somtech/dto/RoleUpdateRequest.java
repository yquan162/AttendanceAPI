package org.somtech.dto;

public class RoleUpdateRequest {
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
