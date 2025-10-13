package org.somtech.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import org.somtech.model.entity.Meeting;
import org.somtech.model.enumerated.MeetingScope;
import org.somtech.model.enumerated.MeetingType;
import org.somtech.util.QrCodeGenerator;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Schema(description = "Meeting data transfer object")
public class MeetingDto {
    private Long id;
    private MeetingType meetingType;
    private String subteam;
    private String token;
    private boolean active;
    private LocalDateTime createdAt;
    @Schema(description = "Meeting name", example = "Weekly Team Sync")
    private String name;
    private String qrCodeImage;
    private int points;
    private MeetingScope scope;
    @Schema(description = "Scheduled start time", example = "2024-02-25T14:30:00")
    private LocalDateTime startTime;
    @Schema(description = "Meeting duration in minutes", example = "60")
    private Integer durationMinutes;
    private List<ScopedSubteamInfo> scopedSubteams;

    public MeetingDto() {
    }

    public MeetingDto(Meeting meeting) {
        this.id = meeting.getId();
        this.meetingType = meeting.getMeetingType();
        this.subteam = meeting.getSubteam();
        this.token = meeting.getToken();
        this.active = meeting.isActive();
        this.createdAt = meeting.getCreatedAt();
        this.name = meeting.getName();
        this.points = meeting.getPoints();
        this.scope = meeting.getScope();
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

        try {
            String qrData = "https://somtech.mx/scan/" + this.token;
            this.qrCodeImage = QrCodeGenerator.generateQRCodeImage(qrData, 250, 250);
        } catch (Exception e) {
            this.qrCodeImage = "";
        }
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
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getQrCodeImage() { return qrCodeImage; }
    public void setQrCodeImage(String qrCodeImage) { this.qrCodeImage = qrCodeImage; }
    public int getPoints() { return points; }
    public void setPoints(int points) { this.points = points; }
    public MeetingScope getScope() { return scope; }
    public void setScope(MeetingScope scope) { this.scope = scope; }
    public LocalDateTime getStartTime() { return startTime; }
    public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }
    public Integer getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(Integer durationMinutes) { this.durationMinutes = durationMinutes; }
    public List<ScopedSubteamInfo> getScopedSubteams() { return scopedSubteams; }
    public void setScopedSubteams(List<ScopedSubteamInfo> scopedSubteams) { this.scopedSubteams = scopedSubteams; }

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