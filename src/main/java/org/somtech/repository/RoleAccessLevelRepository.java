package org.somtech.repository;

import org.somtech.model.entity.RoleAccessLevel;
import org.somtech.model.entity.RoleAccessLevelId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Set;

@Repository
public interface RoleAccessLevelRepository extends JpaRepository<RoleAccessLevel, RoleAccessLevelId> {
    List<RoleAccessLevel> findByRole(String role);

    @Query("SELECT ral FROM RoleAccessLevel ral WHERE ral.role IN :roles")
    List<RoleAccessLevel> findByRoles(@Param("roles") Set<String> roles);

    boolean existsByRoleAndAccessLevel_Level(String role, Integer level);

    void deleteByRoleAndAccessLevel_Level(String role, Integer level);
}