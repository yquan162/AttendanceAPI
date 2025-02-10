package org.somtech.dto;

import java.util.List;

public class UserProfileDto {
    private Long id;
    private String username;
    private String role;
    private List<AttendanceHistoryDto> attendanceHistory;
    private List<AbsenceRequestDto> absenceRequests;
    private int totalPoints;
    private boolean totpEnabled;

    public UserProfileDto() {
    }

    public UserProfileDto(Long id, String username, String role,
                          List<AttendanceHistoryDto> attendanceHistory, int totalPoints,
                          List<AbsenceRequestDto> absenceRequests, boolean totpEnabled) {
        this.id = id;
        this.username = username;
        this.role = role;
        this.attendanceHistory = attendanceHistory;
        this.totalPoints = totalPoints;
        this.absenceRequests = absenceRequests;
        this.totpEnabled = totpEnabled;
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
    public List<AbsenceRequestDto> getAbsenceRequests() { return absenceRequests; }
    public void setAbsenceRequests(List<AbsenceRequestDto> absenceRequests) {
        this.absenceRequests = absenceRequests;
    }
    public boolean isTotpEnabled() { return totpEnabled; }
    public void setTotpEnabled(boolean totpEnabled) { this.totpEnabled = totpEnabled; }
}