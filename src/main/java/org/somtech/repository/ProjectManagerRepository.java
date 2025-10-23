package org.somtech.repository;

import org.somtech.model.entity.ProjectManager;
import org.somtech.model.entity.ProjectUserId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ProjectManagerRepository extends JpaRepository<ProjectManager, ProjectUserId> {
    
    // Find all projects a user is managing
    List<ProjectManager> findByUserId(Long userId);
    
    // Check if a user is a manager of a specific project
    @Query("SELECT COUNT(pm) > 0 FROM ProjectManager pm WHERE pm.id.projectId = :projectId AND pm.id.userId = :userId")
    boolean existsByProjectIdAndUserId(@Param("projectId") Long projectId, @Param("userId") Long userId);
    
    // Find all managers of a specific project (with user info loaded)
    @Query("SELECT pm FROM ProjectManager pm LEFT JOIN FETCH pm.user WHERE pm.project.id = :projectId")
    List<ProjectManager> findManagersByProjectId(@Param("projectId") Long projectId);
    
    // Count managers for a specific project
    @Query("SELECT COUNT(pm) FROM ProjectManager pm WHERE pm.id.projectId = :projectId")
    long countByProjectId(@Param("projectId") Long projectId);
    
    // Delete all manager roles for a specific user
    @Modifying
    @Query("DELETE FROM ProjectManager pm WHERE pm.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);
}
