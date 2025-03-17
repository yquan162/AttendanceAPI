package org.somtech.model.entity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonManagedReference;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "access_level")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AccessLevel {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Integer level;

    @Column(nullable = false)
    private String name;

    private String description;

    @OneToMany(mappedBy = "accessLevel", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnoreProperties("accessLevel") // This breaks the circular reference
    private Set<RoleAccessLevel> roles = new HashSet<>();

    /**
     * Convenience method to check if this level is higher access than another level
     * (Remember: Lower number = higher access in our system)
     */
    public boolean hasHigherAccessThan(AccessLevel other) {
        return this.level < other.level;
    }

    /**
     * Convenience method to check if this level is equal or higher access than another level
     */
    public boolean hasEqualOrHigherAccessThan(AccessLevel other) {
        return this.level <= other.level;
    }
}