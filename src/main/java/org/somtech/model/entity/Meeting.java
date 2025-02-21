package org.somtech.model.entity;

import jakarta.persistence.*;
import org.somtech.model.enumerated.MeetingType;

import java.time.LocalDateTime;

@Entity
public class Meeting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    private MeetingType meetingType;

    // For subteam meetings, store the subteam name (e.g., "SOFTWARE", "ELECTRICAL", etc.)
    private String subteam;

    // A unique token used in the QR code to identify this meeting.
    private String token;

    // When true, attendance can still be recorded.
    private boolean active;

    private LocalDateTime createdAt;

    private String name;

    @Column(nullable = true)
    private String customTypeName;

    @Column(nullable = true)
    private String customCategory;

    @Column(nullable = false)
    private int points;

    // Getters and setters

    public Long getId() {
        return id;
    }

    public MeetingType getMeetingType() {
        return meetingType;
    }

    public void setMeetingType(MeetingType meetingType) {
        this.meetingType = meetingType;
    }

    public String getSubteam() {
        return subteam;
    }

    public void setSubteam(String subteam) {
        this.subteam = subteam;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getName() { return name; }

    public void setName(String name) { this.name = name; }

    public String getCustomTypeName() { return customTypeName; }

    public void setCustomTypeName(String customTypeName) { this.customTypeName = customTypeName; }

    public String getCustomCategory() { return customCategory; }

    public void setCustomCategory(String customCategory) { this.customCategory = customCategory; }

    public int getPoints() { return points; }

    public void setPoints(int points) { this.points = points; }
}
