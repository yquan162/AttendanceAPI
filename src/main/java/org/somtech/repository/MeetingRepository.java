package org.somtech.repository;

import org.somtech.model.Meeting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MeetingRepository extends JpaRepository<Meeting, Long> {
    Optional<Meeting> findByToken(String token);
    List<Meeting> findByNameContainingIgnoreCase(String name);
}
