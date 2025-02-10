package org.somtech.repository;

import org.somtech.model.request.AbsenceRequest;
import org.somtech.model.AbsenceStatus;
import org.somtech.model.Meeting;
import org.somtech.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface AbsenceRequestRepository extends JpaRepository<AbsenceRequest, Long> {
    List<AbsenceRequest> findByUser(User user);
    List<AbsenceRequest> findByStatus(AbsenceStatus status);
    List<AbsenceRequest> findByMeeting(Meeting meeting);
    boolean existsByUserAndMeeting(User user, Meeting meeting);
    Optional<AbsenceRequest> findByUserAndMeeting(User user, Meeting meeting);
}