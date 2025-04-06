package org.somtech.repository;

import org.somtech.model.request.AbsenceRequest;
import org.somtech.model.enumerated.AbsenceStatus;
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
public interface AbsenceRequestRepository extends JpaRepository<AbsenceRequest, Long> {
    List<AbsenceRequest> findByUser(User user);
    List<AbsenceRequest> findByStatus(AbsenceStatus status);
    List<AbsenceRequest> findByMeeting(Meeting meeting);
    boolean existsByUserAndMeeting(User user, Meeting meeting);
    Optional<AbsenceRequest> findByUserAndMeeting(User user, Meeting meeting);
    Page<AbsenceRequest> findByStatus(AbsenceStatus status, Pageable pageable);
    Page<AbsenceRequest> findByUser(User user, Pageable pageable);
    @Query("SELECT COUNT(ar) FROM AbsenceRequest ar " +
            "WHERE ar.user = :user AND ar.status = :status")
    long countByUserAndStatus(@Param("user") User user,
                              @Param("status") AbsenceStatus status);
    @Modifying
    @Query("DELETE FROM AbsenceRequest ar WHERE ar.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);

    @Modifying
    @Query("DELETE FROM AbsenceRequest ar WHERE ar.meeting.id = :meetingId")
    void deleteByMeetingId(@Param("meetingId") Long meetingId);
}