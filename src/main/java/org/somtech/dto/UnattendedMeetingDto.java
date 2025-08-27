package org.somtech.dto;

import org.somtech.model.entity.Meeting;
import org.somtech.model.enumerated.MeetingScope;
import org.somtech.model.enumerated.MeetingType;

import java.time.LocalDateTime;

public class UnattendedMeetingDto {
    private Long id;
    private String name;
    private MeetingType meetingType;
    private LocalDateTime createdAt;
    private String token;
    private MeetingScope scope;
    private String subteam;
    private int points;

    public UnattendedMeetingDto(Meeting meeting) {
        this.id = meeting.getId();
        this.name = meeting.getName();
        this.meetingType = meeting.getMeetingType();
        this.createdAt = meeting.getCreatedAt();
        this.token = meeting.getToken();
        this.scope = meeting.getScope();
        this.subteam = meeting.getSubteam();
        this.points = meeting.getPoints();
    }

    // Getters
    public Long getId() { return id; }
    public String getName() { return name; }
    public MeetingType getMeetingType() { return meetingType; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public String getToken() { return token; }
    public MeetingScope getScope() { return scope; }
    public String getSubteam() { return subteam; }
    public int getPoints() { return points; }
}