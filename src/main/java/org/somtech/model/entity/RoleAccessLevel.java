package org.somtech.model.entity;

import com.fasterxml.jackson.annotation.JsonBackReference;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "role_access_level")
@Data
@NoArgsConstructor
@AllArgsConstructor
@IdClass(RoleAccessLevelId.class)
public class RoleAccessLevel {
    @Id
    private String role;

    @Id
    @ManyToOne
    @JoinColumn(name = "level_id")
    @JsonIgnoreProperties("roles") // This breaks the circular reference
    private AccessLevel accessLevel;
}