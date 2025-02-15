package org.somtech.repository;

import org.somtech.model.entity.Meeting;
import org.somtech.model.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MeetingRepository extends JpaRepository<Meeting, Long> {
    Optional<Meeting> findByToken(String token);
    List<Meeting> findByNameContainingIgnoreCase(String name);
    @Query("SELECT m FROM Meeting m WHERE NOT EXISTS " +
            "(SELECT a FROM Attendance a WHERE a.meeting = m AND a.user = :user)")
    List<Meeting> findMeetingsNotAttendedByUser(@Param("user") User user);
    @Query("SELECT m FROM Meeting m WHERE NOT EXISTS (SELECT a FROM Attendance a WHERE a.meeting = m AND a.user = :user)")
    Page<Meeting> findMeetingsNotAttendedByUser(@Param("user") User user, Pageable pageable);
}
