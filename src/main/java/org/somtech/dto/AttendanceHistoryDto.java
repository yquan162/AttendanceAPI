package org.somtech.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

public class AttendanceHistoryDto {
    private LocalDateTime timestamp;
    private String meetingType;
    private String meetingName;
    private String subteam;
    private Long meetingId;
    private String meetingToken;
    private int points;
    @Schema(description = "Attendance status", example = "EXCUSED")
    private String status;
    private LocalDateTime startTime;
    private Integer durationMinutes;

    public AttendanceHistoryDto(LocalDateTime timestamp, String meetingType,
                                String meetingName, String subteam, Long meetingId,
                                String meetingToken, int points, String status,
                                LocalDateTime startTime, Integer durationMinutes) {
        this.timestamp = timestamp;
        this.meetingType = meetingType;
        this.meetingName = meetingName;
        this.subteam = subteam;
        this.meetingId = meetingId;
        this.meetingToken = meetingToken;
        this.points = points;
        this.status = status;
        this.startTime = startTime;
        this.durationMinutes = durationMinutes;
    }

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
    public LocalDateTime getStartTime() { return startTime; }
    public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }
    public Integer getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(Integer durationMinutes) { this.durationMinutes = durationMinutes; }
}