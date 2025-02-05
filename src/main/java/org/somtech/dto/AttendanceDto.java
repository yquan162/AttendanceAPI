package org.somtech.dto;

import java.time.LocalDateTime;

public class AttendanceDto {
    private Long userId;
    private String username;
    private LocalDateTime timestamp;

    public AttendanceDto() {
    }

    public AttendanceDto(Long userId, String username, LocalDateTime timestamp) {
        this.userId = userId;
        this.username = username;
        this.timestamp = timestamp;
    }

    // Getters and Setters
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }
}