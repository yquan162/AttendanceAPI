package org.somtech.model.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserAccessLevelId implements Serializable {
    private Long user;
    private Long accessLevel;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        UserAccessLevelId that = (UserAccessLevelId) o;

        if (user != null ? !user.equals(that.user) : that.user != null) return false;
        return accessLevel != null ? accessLevel.equals(that.accessLevel) : that.accessLevel == null;
    }

    @Override
    public int hashCode() {
        int result = user != null ? user.hashCode() : 0;
        result = 31 * result + (accessLevel != null ? accessLevel.hashCode() : 0);
        return result;
    }
}