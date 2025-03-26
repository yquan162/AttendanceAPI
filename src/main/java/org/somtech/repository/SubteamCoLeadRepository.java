package org.somtech.repository;

import org.somtech.model.entity.SubteamCoLead;
import org.somtech.model.entity.SubteamUserId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SubteamCoLeadRepository extends JpaRepository<SubteamCoLead, SubteamUserId> {
    List<SubteamCoLead> findByUserId(Long userId);
    @Query("SELECT COUNT(c) > 0 FROM SubteamCoLead c WHERE c.id.subteamId = :subteamId AND c.id.userId = :userId")
    boolean existsBySubteamIdAndUserId(@Param("subteamId") Long subteamId, @Param("userId") Long userId);
    @Query("SELECT c FROM SubteamCoLead c LEFT JOIN FETCH c.user WHERE c.subteam.id = :subteamId")
    List<SubteamCoLead> findCoLeadsBySubteamId(@Param("subteamId") Long subteamId);
    @Modifying
    @Query("DELETE FROM SubteamCoLead scl WHERE scl.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);
}