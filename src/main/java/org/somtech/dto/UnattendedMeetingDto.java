package org.somtech.dto;

import org.somtech.model.entity.Meeting;
import org.somtech.model.enumerated.MeetingScope;
import org.somtech.model.enumerated.MeetingType;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

public class UnattendedMeetingDto {
    private Long id;
    private String name;
    private MeetingType meetingType;
    private LocalDateTime createdAt;
    private String token;
    private MeetingScope scope;
    private String subteam;
    private int points;
    private LocalDateTime startTime;
    private Integer durationMinutes;
    private List<ScopedSubteamInfo> scopedSubteams;

    public UnattendedMeetingDto(Meeting meeting) {
        this.id = meeting.getId();
        this.name = meeting.getName();
        this.meetingType = meeting.getMeetingType();
        this.createdAt = meeting.getCreatedAt();
        this.token = meeting.getToken();
        this.scope = meeting.getScope();
        this.subteam = meeting.getSubteam();
        this.points = meeting.getPoints();
        this.startTime = meeting.getStartTime();
        this.durationMinutes = meeting.getDurationMinutes();

        // Populate scopedSubteams for any subteam-scoped meeting (not GLOBAL)
        if (meeting.getScope() != MeetingScope.GLOBAL &&
                meeting.getMeetingSubteams() != null &&
                !meeting.getMeetingSubteams().isEmpty()) {
            this.scopedSubteams = meeting.getMeetingSubteams().stream()
                    .map(ms -> new ScopedSubteamInfo(
                            ms.getSubteam().getId(),
                            ms.getSubteam().getName()
                    ))
                    .collect(Collectors.toList());
        } else {
            this.scopedSubteams = null;
        }
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public MeetingType getMeetingType() { return meetingType; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public String getToken() { return token; }
    public MeetingScope getScope() { return scope; }
    public String getSubteam() { return subteam; }
    public int getPoints() { return points; }
    public LocalDateTime getStartTime() { return startTime; }
    public Integer getDurationMinutes() { return durationMinutes; }
    public List<ScopedSubteamInfo> getScopedSubteams() { return scopedSubteams; }

    public static class ScopedSubteamInfo {
        private Long id;
        private String name;

        public ScopedSubteamInfo(Long id, String name) {
            this.id = id;
            this.name = name;
        }

        public Long getId() { return id; }
        public String getName() { return name; }
    }
}