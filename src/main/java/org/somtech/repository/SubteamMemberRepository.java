package org.somtech.repository;

import org.somtech.model.entity.SubteamMember;
import org.somtech.model.entity.SubteamUserId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SubteamMemberRepository extends JpaRepository<SubteamMember, SubteamUserId> {
    List<SubteamMember> findByUserId(Long userId);
    @Query("SELECT COUNT(m) > 0 FROM SubteamMember m WHERE m.id.subteamId = :subteamId AND m.id.userId = :userId")
    boolean existsBySubteamIdAndUserId(@Param("subteamId") Long subteamId, @Param("userId") Long userId);
    @Query("SELECT m FROM SubteamMember m WHERE m.id.subteamId = :subteamId")
    Page<SubteamMember> findBySubteamId(@Param("subteamId") Long subteamId, Pageable pageable);

    // If you need non-paginated version
    @Query("SELECT m FROM SubteamMember m WHERE m.id.subteamId = :subteamId")
    List<SubteamMember> findBySubteamId(@Param("subteamId") Long subteamId);
    @Modifying
    @Query("DELETE FROM SubteamMember sm WHERE sm.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);
}
