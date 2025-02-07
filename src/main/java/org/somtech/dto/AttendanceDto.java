package org.somtech.dto;

import java.time.LocalDateTime;

public class AttendanceDto {
    private Long userId;
    private String username;
    private LocalDateTime timestamp;
    private String status;  // Added status field

    // Default constructor (required for JPA/JSON serialization)
    public AttendanceDto() {
    }

    // Updated constructor with status parameter
    public AttendanceDto(Long userId, String username, LocalDateTime timestamp, String status) {
        this.userId = userId;
        this.username = username;
        this.timestamp = timestamp;
        this.status = status;
    }

    // Existing 3-param constructor (keep if needed for other use cases)
    public AttendanceDto(Long userId, String username, LocalDateTime timestamp) {
        this(userId, username, timestamp, "PRESENT"); // Default status
    }

    // Getters and setters
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}