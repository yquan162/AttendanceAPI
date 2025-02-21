package org.somtech.model.entity;

import jakarta.persistence.*;
import org.somtech.model.enumerated.AttendanceStatus;
import org.somtech.model.entity.Meeting;
import org.somtech.model.entity.User;

import java.time.LocalDateTime;

@Entity
@Table(
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_attendance_user_meeting",
                        columnNames = {"user_id", "meeting_id"}
                )
        }
)
public class Attendance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // The member who attended.
    @ManyToOne
    private User user;

    // The meeting the user attended.
    @ManyToOne
    private Meeting meeting;

    private LocalDateTime timestamp;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AttendanceStatus status = AttendanceStatus.PRESENT;
    // Getters and setters

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public Meeting getMeeting() {
        return meeting;
    }

    public void setMeeting(Meeting meeting) {
        this.meeting = meeting;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }

    public AttendanceStatus getStatus() { return status; }

    public void setStatus(AttendanceStatus status) { this.status = status; }
}
