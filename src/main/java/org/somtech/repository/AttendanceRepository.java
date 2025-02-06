package org.somtech.repository;

import org.somtech.model.Attendance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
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
}