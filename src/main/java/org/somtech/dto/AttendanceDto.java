package org.somtech.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

public class AttendanceDto {
    @Schema(
            description = "User ID associated with attendance",
            example = "456",
            accessMode = Schema.AccessMode.READ_ONLY
    )
    private Long userId;
    @Schema(
            description = "Username who attended",
            example = "jane.smith",
            accessMode = Schema.AccessMode.READ_ONLY
    )
    private String username;
    @Schema(
            description = "Timestamp of attendance recording",
            example = "2024-02-25T14:30:00",
            accessMode = Schema.AccessMode.READ_ONLY
    )
    private String realName;
    @Schema(
            description = "Preferred name of user",
            example = "John Doe",
            accessMode = Schema.AccessMode.READ_ONLY
    )
    private LocalDateTime timestamp;
    @Schema(
            description = "Attendance status",
            example = "PRESENT",
            accessMode = Schema.AccessMode.READ_ONLY,
            allowableValues = {"PRESENT", "EXCUSED"}
    )
    private String status;  // Added status field
    // Default constructor (required for JPA/JSON serialization)
    public AttendanceDto() {
    }

    // Updated constructor with status parameter
    public AttendanceDto(Long userId, String username, String realName, LocalDateTime timestamp, String status) {
        this.userId = userId;
        this.username = username;
        this.realName = realName;
        this.timestamp = timestamp;
        this.status = status;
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
    public String getRealName() { return realName; }
    public void setRealName(String realName) { this.realName = realName; }
}