package org.somtech.model.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RoleAccessLevelId implements Serializable {
    private String role;
    private Long accessLevel; // This should match the ID field type in AccessLevel

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        RoleAccessLevelId that = (RoleAccessLevelId) o;

        if (role != null ? !role.equals(that.role) : that.role != null) return false;
        return accessLevel != null ? accessLevel.equals(that.accessLevel) : that.accessLevel == null;
    }

    @Override
    public int hashCode() {
        int result = role != null ? role.hashCode() : 0;
        result = 31 * result + (accessLevel != null ? accessLevel.hashCode() : 0);
        return result;
    }
}