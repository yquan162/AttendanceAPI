package org.somtech.repository;

import org.somtech.model.entity.Subteam;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SubteamRepository extends JpaRepository<Subteam, Long> {
    List<Subteam> findByLeadId(Long userId);
    @Query("SELECT s FROM Subteam s LEFT JOIN FETCH s.coLeads WHERE s.id = :id")
    Optional<Subteam> findByIdWithCoLeads(@Param("id") Long id);
    @Query("SELECT s FROM Subteam s LEFT JOIN FETCH s.coLeads")
    Page<Subteam> findAllWithCoLeads(Pageable pageable);
    boolean existsByNameIgnoreCase(String name);
    Optional<Subteam> findByName(String name);
}