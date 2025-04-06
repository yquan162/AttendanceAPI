package org.somtech.repository;

import org.somtech.model.entity.Attendance;
import org.somtech.model.entity.Meeting;
import org.somtech.model.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface AttendanceRepository extends JpaRepository<Attendance, Long> {
    @Query("SELECT a FROM Attendance a JOIN FETCH a.meeting WHERE a.user.id = ?1")
    List<Attendance> findByUserIdWithMeeting(Long userId);

    @Query("SELECT a FROM Attendance a JOIN FETCH a.user WHERE a.meeting.id = ?1")
    List<Attendance> findByMeetingIdWithUser(Long meetingId);

    Optional<Attendance> findByUserIdAndMeetingId(Long userId, Long meetingId);

    Optional<Attendance> findByUserAndMeeting(User user, Meeting meeting);
    boolean existsByUserIdAndMeetingId(Long userId, Long meetingId);
    Page<Attendance> findByMeetingId(Long meetingId, Pageable pageable);
    Page<Attendance> findByUserId(Long userId, Pageable pageable);
    @Query("SELECT a FROM Attendance a " +
            "JOIN FETCH a.meeting " +
            "WHERE a.user = :user")
    Page<Attendance> findByUserWithMeeting(@Param("user") User user, Pageable pageable);

    @Modifying
    @Query("DELETE FROM Attendance a WHERE a.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);

    @Modifying
    @Query("DELETE FROM Attendance a WHERE a.meeting.id = :meetingId")
    void deleteByMeetingId(@Param("meetingId") Long meetingId);

}