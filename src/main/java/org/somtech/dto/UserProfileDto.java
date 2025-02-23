package org.somtech.dto;

import lombok.Getter;
import lombok.Setter;
import org.somtech.model.enumerated.SubtaskStatus;

import java.time.LocalDateTime;
import java.util.List;
@Getter
@Setter
public class UserProfileDto {
    private Long id;
    private String username;
    private String role;
    private int totalPoints;
    private long pendingAbsences;
    private boolean totpEnabled;
    private String realName;
    private String email;

    // New subteam-related fields
    private List<SubteamRole> subteamRoles;
    private List<SubtaskInfo> assignedTasks;

    public record SubteamRole(
            Long subteamId,
            String subteamName,
            String role  // LEAD, CO_LEAD, or MEMBER
    ) {}

    public record SubtaskInfo(
            Long taskId,
            String title,
            SubtaskStatus status,
            LocalDateTime dueDate,
            String subteamName,
            String assignedBy,
            String assignedByName,
            String assignedByEmail
    ) {}

    // Updated constructor
    public UserProfileDto(Long id, String username, String role,
                          int totalPoints, long pendingAbsences, boolean totpEnabled, String realName,
                          String email, List<SubteamRole> subteamRoles, List<SubtaskInfo> assignedTasks) {
        this.id = id;
        this.username = username;
        this.role = role;
        this.totalPoints = totalPoints;
        this.pendingAbsences = pendingAbsences;
        this.totpEnabled = totpEnabled;
        this.subteamRoles = subteamRoles;
        this.assignedTasks = assignedTasks;
        this.realName = realName;
        this.email = email;
    }
}