package org.somtech.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import org.somtech.model.entity.Meeting;
import org.somtech.model.enumerated.MeetingScope;
import org.somtech.model.enumerated.MeetingType;
import org.somtech.util.QrCodeGenerator;

import java.time.LocalDateTime;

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
        this.startTime = meeting.getStartTime();  // Add this
        this.durationMinutes = meeting.getDurationMinutes();  // Add this
        try {
            String qrData = "https://somtech.mx/api/attendance/scan/" + this.token;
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
}