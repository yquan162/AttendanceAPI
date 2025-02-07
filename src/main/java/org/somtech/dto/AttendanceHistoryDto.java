package org.somtech.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

public class AttendanceHistoryDto {
    private LocalDateTime timestamp;
    private String meetingType;
    private String meetingName;
    private String subteam;      // Added
    private Long meetingId;       // Added
    private String meetingToken;  // Added
    private int points;
    @Schema(description = "Attendance status", example = "EXCUSED")
    private String status;

    public AttendanceHistoryDto(LocalDateTime timestamp, String meetingType,
                                String meetingName, String subteam, Long meetingId,
                                String meetingToken, int points, String status) {
        this.timestamp = timestamp;
        this.meetingType = meetingType;
        this.meetingName = meetingName;
        this.subteam = subteam;
        this.meetingId = meetingId;
        this.meetingToken = meetingToken;
        this.points = points;
        this.status = status;
    }

    // Getters and Setters
    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }
    public String getMeetingType() { return meetingType; }
    public void setMeetingType(String meetingType) { this.meetingType = meetingType; }
    public int getPoints() { return points; }
    public void setPoints(int points) { this.points = points; }
    public String getMeetingName() { return meetingName; }
    public String getSubteam() { return subteam; }
    public Long getMeetingId() { return meetingId; }
    public String getMeetingToken() { return meetingToken; }
    @JsonProperty("status")
    public String getStatus() { return status; }
}