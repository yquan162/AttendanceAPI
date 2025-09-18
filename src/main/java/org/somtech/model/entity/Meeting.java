package org.somtech.model.entity;

import jakarta.persistence.*;
import org.somtech.model.enumerated.MeetingScope;
import org.somtech.model.enumerated.MeetingType;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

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

    @Enumerated(EnumType.STRING)
    @Column(name = "scope", nullable = false)
    private MeetingScope scope = MeetingScope.GLOBAL;

    @OneToMany(mappedBy = "meeting", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<MeetingSubteam> meetingSubteams = new HashSet<>();

    @Column(name = "start_time")
    private LocalDateTime startTime;

    @Column(name = "duration_minutes")
    private Integer durationMinutes;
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

    public MeetingScope getScope() { return scope; }

    public void setScope(MeetingScope scope) { this.scope = scope; }

    public Set<MeetingSubteam> getMeetingSubteams() { return meetingSubteams; }

    public void setMeetingSubteams(Set<MeetingSubteam> meetingSubteams) { this.meetingSubteams = meetingSubteams; }
    public LocalDateTime getStartTime() { return startTime; }
    public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }
    public Integer getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(Integer durationMinutes) { this.durationMinutes = durationMinutes; }


    // Helper method to add a subteam to a multi-subteam meeting
    public void addSubteam(Subteam subteam) {
        MeetingSubteam meetingSubteam = new MeetingSubteam();
        meetingSubteam.setMeeting(this);
        meetingSubteam.setSubteam(subteam);
        this.meetingSubteams.add(meetingSubteam);
    }

    // Helper method to remove a subteam from a multi-subteam meeting
    public void removeSubteam(Subteam subteam) {
        this.meetingSubteams.removeIf(ms -> ms.getSubteam().getId().equals(subteam.getId()));
    }

    public LocalDateTime getEffectiveStartTime() {
        return startTime != null ? startTime : createdAt;
    }

    public Integer getEffectiveDurationMinutes() {
        return durationMinutes != null ? durationMinutes : 60;
    }
}