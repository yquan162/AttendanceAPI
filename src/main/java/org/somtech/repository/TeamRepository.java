package org.somtech.repository;

import org.somtech.model.entity.Team;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TeamRepository extends JpaRepository<Team, Long> {
    
    // Find teams by lead user ID
    List<Team> findByLeadId(Long userId);
    
    // Find teams by project ID
    List<Team> findByProjectId(Long projectId);
    
    // Find teams by project ID (paginated)
    Page<Team> findByProjectId(Long projectId, Pageable pageable);
    
    // Find teams without a project (orphaned/independent teams)
    List<Team> findByProjectIdIsNull();
    
    // Find team with co-leads eagerly loaded
    @Query("SELECT t FROM Team t LEFT JOIN FETCH t.coLeads WHERE t.id = :id")
    Optional<Team> findByIdWithCoLeads(@Param("id") Long id);
    
    // Find all teams with co-leads (paginated)
    @Query("SELECT DISTINCT t FROM Team t LEFT JOIN FETCH t.coLeads")
    Page<Team> findAllWithCoLeads(Pageable pageable);
    
    // Check if name exists within a specific project (for scoped uniqueness)
    @Query("SELECT COUNT(t) > 0 FROM Team t WHERE t.project.id = :projectId AND LOWER(t.name) = LOWER(:name)")
    boolean existsByProjectIdAndNameIgnoreCase(@Param("projectId") Long projectId, @Param("name") String name);
    
    // Check if name exists globally for teams without a project (for scoped uniqueness)
    @Query("SELECT COUNT(t) > 0 FROM Team t WHERE t.project.id IS NULL AND LOWER(t.name) = LOWER(:name)")
    boolean existsByProjectIdIsNullAndNameIgnoreCase(@Param("name") String name);
    
    // Find team by name within a project
    @Query("SELECT t FROM Team t WHERE t.project.id = :projectId AND t.name = :name")
    Optional<Team> findByProjectIdAndName(@Param("projectId") Long projectId, @Param("name") String name);
    
    // Find team by name (for teams without a project)
    Optional<Team> findByNameAndProjectIdIsNull(String name);
    
    // Check if team has any subteams (to prevent deletion)
    @Query("SELECT COUNT(s) > 0 FROM Subteam s WHERE s.team.id = :teamId")
    boolean hasSubteams(@Param("teamId") Long teamId);
}
