package org.somtech.repository;

import org.somtech.model.entity.Subteam;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SubteamRepository extends JpaRepository<Subteam, Long> {
    // Find subteams by lead
    List<Subteam> findByLeadId(Long userId);
    
    // Find subteams by team
    List<Subteam> findByTeamId(Long teamId);
    
    // Find subteam with co-leads eagerly loaded
    @Query("SELECT s FROM Subteam s LEFT JOIN FETCH s.coLeads WHERE s.id = :id")
    Optional<Subteam> findByIdWithCoLeads(@Param("id") Long id);
    
    // Find all subteams with co-leads (paginated)
    @Query("SELECT s FROM Subteam s LEFT JOIN FETCH s.coLeads")
    Page<Subteam> findAllWithCoLeads(Pageable pageable);
    
    // DEPRECATED: Check if name exists globally (old behavior before teams)
    @Deprecated
    boolean existsByNameIgnoreCase(String name);
    
    // NEW: Check if name exists within a specific team (scoped uniqueness)
    @Query("SELECT COUNT(s) > 0 FROM Subteam s WHERE s.team.id = :teamId AND LOWER(s.name) = LOWER(:name)")
    boolean existsByTeamIdAndNameIgnoreCase(@Param("teamId") Long teamId, @Param("name") String name);
    
    // Find subteam by name (global search)
    Optional<Subteam> findByName(String name);
    
    // Find subteam by name within a team
    @Query("SELECT s FROM Subteam s WHERE s.team.id = :teamId AND s.name = :name")
    Optional<Subteam> findByTeamIdAndName(@Param("teamId") Long teamId, @Param("name") String name);

    @Modifying
    @Query("DELETE FROM Subteam s WHERE s.id = :id")
    void deleteSubteamById(@Param("id") Long id);
}
