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

    @Query("SELECT DISTINCT m FROM Meeting m " +
            "LEFT JOIN m.meetingSubteams ms " +
            "WHERE NOT EXISTS (SELECT a FROM Attendance a WHERE a.meeting = m AND a.user = :user) " +
            "AND (m.scope = 'GLOBAL' " +
            "OR (m.scope = 'SUBTEAM' AND m.subteam IN :subteamNames) " +
            "OR (m.scope = 'MULTI_SUBTEAM' AND ms.subteam.id IN :subteamIds))")
    Page<Meeting> findRelevantMeetingsNotAttendedByUser(
            @Param("user") User user,
            @Param("subteamNames") List<String> subteamNames,
            @Param("subteamIds") List<Long> subteamIds,
            Pageable pageable);

    @Query("SELECT DISTINCT m FROM Meeting m " +
            "LEFT JOIN m.meetingSubteams ms " +
            "WHERE m.scope = 'GLOBAL' " +
            "OR (m.scope = 'SUBTEAM' AND m.subteam IN :subteamNames) " +
            "OR (m.scope = 'MULTI_SUBTEAM' AND ms.subteam.id IN :subteamIds)")
    Page<Meeting> findMeetingsRelevantToUser(
            @Param("subteamNames") List<String> subteamNames,
            @Param("subteamIds") List<Long> subteamIds,
            Pageable pageable);
}