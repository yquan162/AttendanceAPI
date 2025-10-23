package org.somtech.repository;

import org.somtech.model.entity.TeamCoLead;
import org.somtech.model.entity.TeamUserId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TeamCoLeadRepository extends JpaRepository<TeamCoLead, TeamUserId> {
    
    // Find all teams a user is co-leading
    List<TeamCoLead> findByUserId(Long userId);
    
    // Check if a user is a co-lead of a specific team
    @Query("SELECT COUNT(tcl) > 0 FROM TeamCoLead tcl WHERE tcl.id.teamId = :teamId AND tcl.id.userId = :userId")
    boolean existsByTeamIdAndUserId(@Param("teamId") Long teamId, @Param("userId") Long userId);
    
    // Find all co-leads of a specific team (with user info loaded)
    @Query("SELECT tcl FROM TeamCoLead tcl LEFT JOIN FETCH tcl.user WHERE tcl.team.id = :teamId")
    List<TeamCoLead> findCoLeadsByTeamId(@Param("teamId") Long teamId);
    
    // Delete all co-lead roles for a specific user
    @Modifying
    @Query("DELETE FROM TeamCoLead tcl WHERE tcl.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);
}
