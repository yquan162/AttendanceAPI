package org.somtech.dto;

import lombok.Data;
import org.somtech.model.entity.AccessLevel;
import org.somtech.model.entity.RoleAccessLevel;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Data
public class AccessLevelDto {
    private Long id;
    private Integer level;
    private String name;
    private String description;
    private List<String> roles;

    public AccessLevelDto(AccessLevel accessLevel) {
        this.id = accessLevel.getId();
        this.level = accessLevel.getLevel();
        this.name = accessLevel.getName();
        this.description = accessLevel.getDescription();

        // Safely extract roles without triggering lazy loading issues
        if (accessLevel.getRoles() != null) {
            try {
                this.roles = new ArrayList<>(accessLevel.getRoles().size());
                for (RoleAccessLevel role : accessLevel.getRoles()) {
                    this.roles.add(role.getRole());
                }
            } catch (Exception e) {
                // In case of any issue with lazy loading, just create an empty list
                this.roles = new ArrayList<>();
            }
        } else {
            this.roles = new ArrayList<>();
        }
    }
}