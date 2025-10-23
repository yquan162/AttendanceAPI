package org.somtech.repository;

import org.somtech.model.entity.TeamMember;
import org.somtech.model.entity.TeamUserId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TeamMemberRepository extends JpaRepository<TeamMember, TeamUserId> {
    
    // Find all teams a user is a member of
    List<TeamMember> findByUserId(Long userId);
    
    // Check if a user is a member of a specific team
    @Query("SELECT COUNT(tm) > 0 FROM TeamMember tm WHERE tm.id.teamId = :teamId AND tm.id.userId = :userId")
    boolean existsByTeamIdAndUserId(@Param("teamId") Long teamId, @Param("userId") Long userId);
    
    // Find all members of a specific team (paginated)
    @Query("SELECT tm FROM TeamMember tm WHERE tm.id.teamId = :teamId")
    Page<TeamMember> findByTeamId(@Param("teamId") Long teamId, Pageable pageable);
    
    // Find all members of a specific team (non-paginated)
    @Query("SELECT tm FROM TeamMember tm WHERE tm.id.teamId = :teamId")
    List<TeamMember> findByTeamId(@Param("teamId") Long teamId);
    
    // Delete all memberships for a specific user
    @Modifying
    @Query("DELETE FROM TeamMember tm WHERE tm.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);
}
