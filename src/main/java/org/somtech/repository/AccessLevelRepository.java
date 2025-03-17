package org.somtech.repository;

import org.somtech.model.entity.AccessLevel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AccessLevelRepository extends JpaRepository<AccessLevel, Long> {
    List<AccessLevel> findByLevelIn(List<Integer> levels);
    Optional<AccessLevel> findByLevel(Integer level);
    List<AccessLevel> findAllByOrderByLevelAsc();
}