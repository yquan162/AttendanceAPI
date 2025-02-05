package org.somtech.dto;

import org.somtech.model.Meeting;
import org.somtech.model.MeetingType;
import java.time.LocalDateTime;

public class MeetingDto {
    private Long id;
    private MeetingType meetingType;
    private String subteam;
    private String token;
    private boolean active;
    private LocalDateTime createdAt;

    public MeetingDto() {
    }

    public MeetingDto(Meeting meeting) {
        this.id = meeting.getId();
        this.meetingType = meeting.getMeetingType();
        this.subteam = meeting.getSubteam();
        this.token = meeting.getToken();
        this.active = meeting.isActive();
        this.createdAt = meeting.getCreatedAt();
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public MeetingType getMeetingType() { return meetingType; }
    public void setMeetingType(MeetingType meetingType) { this.meetingType = meetingType; }
    public String getSubteam() { return subteam; }
    public void setSubteam(String subteam) { this.subteam = subteam; }
    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}