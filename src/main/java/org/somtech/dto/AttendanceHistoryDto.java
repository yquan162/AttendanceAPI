package org.somtech.dto;

import java.time.LocalDateTime;

public class AttendanceHistoryDto {
    private LocalDateTime timestamp;
    private String meetingType;
    private int points;
    private String status;
    private String meetingName;

    public AttendanceHistoryDto() {
    }

    public AttendanceHistoryDto(LocalDateTime timestamp, String meetingType,
                                String meetingName, int points, String status) {
        this.timestamp = timestamp;
        this.meetingType = meetingType;
        this.meetingName = meetingName;  // <-- Added parameter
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
}