package org.somtech.dto;

public class UserProfileDto {
    private Long id;
    private String username;
    private String role;
    private int totalPoints;
    private int pendingAbsences;  // New field
    private boolean totpEnabled;

    public UserProfileDto() {
    }

    // Updated constructor
    public UserProfileDto(Long id, String username, String role,
                          int totalPoints, int pendingAbsences, boolean totpEnabled) {
        this.id = id;
        this.username = username;
        this.role = role;
        this.totalPoints = totalPoints;
        this.pendingAbsences = pendingAbsences;
        this.totpEnabled = totpEnabled;
    }

    // Getters and setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public int getTotalPoints() { return totalPoints; }
    public void setTotalPoints(int totalPoints) { this.totalPoints = totalPoints; }

    public int getPendingAbsences() { return pendingAbsences; }  // New getter
    public void setPendingAbsences(int pendingAbsences) {  // New setter
        this.pendingAbsences = pendingAbsences;
    }

    public boolean isTotpEnabled() { return totpEnabled; }
    public void setTotpEnabled(boolean totpEnabled) { this.totpEnabled = totpEnabled; }
}