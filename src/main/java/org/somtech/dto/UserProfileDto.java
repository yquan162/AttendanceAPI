package org.somtech.dto;

import java.util.List;

public class UserProfileDto {
    private Long id;
    private String username;
    private String role;
    private List<AttendanceHistoryDto> attendanceHistory;
    private int totalPoints;

    public UserProfileDto() {
    }

    public UserProfileDto(Long id, String username, String role,
                          List<AttendanceHistoryDto> attendanceHistory, int totalPoints) {
        this.id = id;
        this.username = username;
        this.role = role;
        this.attendanceHistory = attendanceHistory;
        this.totalPoints = totalPoints;
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public List<AttendanceHistoryDto> getAttendanceHistory() { return attendanceHistory; }
    public void setAttendanceHistory(List<AttendanceHistoryDto> attendanceHistory) {
        this.attendanceHistory = attendanceHistory;
    }
    public int getTotalPoints() { return totalPoints; }
    public void setTotalPoints(int totalPoints) { this.totalPoints = totalPoints; }
}