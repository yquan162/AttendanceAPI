package org.somtech.dto;

import org.somtech.model.request.AbsenceRequest;
import java.time.LocalDateTime;

public class AbsenceRequestDto {
    private Long id;
    private Long meetingId;
    private String meetingToken;
    private String meetingType;
    private LocalDateTime meetingCreatedAt;
    private String reason;
    private String status;
    private LocalDateTime createdAt;
    private String adminComment;
    private String meetingName;
    private LocalDateTime meetingStartTime;
    private Integer meetingDurationMinutes;

    // User information fields
    private Long userId;
    private String username;
    private String userRealName;
    private String userEmail;

    public AbsenceRequestDto(AbsenceRequest absenceRequest) {
        this.id = absenceRequest.getId();
        this.meetingId = absenceRequest.getMeeting().getId();
        this.meetingToken = absenceRequest.getMeeting().getToken();
        this.meetingType = absenceRequest.getMeeting().getMeetingType().name();
        this.meetingCreatedAt = absenceRequest.getMeeting().getCreatedAt();
        this.reason = absenceRequest.getReason();
        this.status = absenceRequest.getStatus().name();
        this.createdAt = absenceRequest.getCreatedAt();
        this.adminComment = absenceRequest.getAdminComment();
        this.meetingName = absenceRequest.getMeeting().getName();
        this.meetingStartTime = absenceRequest.getMeeting().getStartTime();
        this.meetingDurationMinutes = absenceRequest.getMeeting().getDurationMinutes();

        // Set user information
        if (absenceRequest.getUser() != null) {
            this.userId = absenceRequest.getUser().getId();
            this.username = absenceRequest.getUser().getUsername();
            this.userRealName = absenceRequest.getUser().getRealName();
            this.userEmail = absenceRequest.getUser().getEmail();
        }
    }

    public Long getId() { return id; }
    public Long getMeetingId() { return meetingId; }
    public String getMeetingToken() { return meetingToken; }
    public String getMeetingType() { return meetingType; }
    public LocalDateTime getMeetingCreatedAt() { return meetingCreatedAt; }
    public String getReason() { return reason; }
    public String getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public String getAdminComment() { return adminComment; }
    public String getMeetingName() { return meetingName; }
    public LocalDateTime getMeetingStartTime() { return meetingStartTime; }
    public Integer getMeetingDurationMinutes() { return meetingDurationMinutes; }

    // User information getters
    public Long getUserId() { return userId; }
    public String getUsername() { return username; }
    public String getUserRealName() { return userRealName; }
    public String getUserEmail() { return userEmail; }
}