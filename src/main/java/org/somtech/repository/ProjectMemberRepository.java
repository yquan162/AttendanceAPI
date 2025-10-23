package org.somtech.repository;

import org.somtech.model.entity.ProjectMember;
import org.somtech.model.entity.ProjectMemberSource;
import org.somtech.model.entity.ProjectUserId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember, ProjectUserId> {
    
    // Find all projects a user is a member of
    List<ProjectMember> findByUserId(Long userId);
    
    // Check if a user is a member of a specific project
    @Query("SELECT COUNT(pm) > 0 FROM ProjectMember pm WHERE pm.id.projectId = :projectId AND pm.id.userId = :userId")
    boolean existsByProjectIdAndUserId(@Param("projectId") Long projectId, @Param("userId") Long userId);
    
    // Find member by project and user (with source info)
    @Query("SELECT pm FROM ProjectMember pm WHERE pm.id.projectId = :projectId AND pm.id.userId = :userId")
    Optional<ProjectMember> findByProjectIdAndUserId(@Param("projectId") Long projectId, @Param("userId") Long userId);
    
    // Find all members of a specific project (paginated)
    @Query("SELECT pm FROM ProjectMember pm WHERE pm.id.projectId = :projectId")
    Page<ProjectMember> findByProjectId(@Param("projectId") Long projectId, Pageable pageable);
    
    // Find all members of a specific project (non-paginated)
    @Query("SELECT pm FROM ProjectMember pm WHERE pm.id.projectId = :projectId")
    List<ProjectMember> findByProjectId(@Param("projectId") Long projectId);
    
    // Find members by source type
    @Query("SELECT pm FROM ProjectMember pm WHERE pm.id.projectId = :projectId AND pm.source = :source")
    List<ProjectMember> findByProjectIdAndSource(@Param("projectId") Long projectId, @Param("source") ProjectMemberSource source);
    
    // Delete all memberships for a specific user
    @Modifying
    @Query("DELETE FROM ProjectMember pm WHERE pm.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);
    
    // Delete members by source (useful for cleanup when team/subteam removed)
    @Modifying
    @Query("DELETE FROM ProjectMember pm WHERE pm.id.projectId = :projectId AND pm.id.userId = :userId AND pm.source = :source")
    void deleteByProjectIdAndUserIdAndSource(@Param("projectId") Long projectId, @Param("userId") Long userId, @Param("source") ProjectMemberSource source);
}
