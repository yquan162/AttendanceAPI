package org.somtech.model.request;

import io.swagger.v3.oas.annotations.media.Schema;
import org.somtech.model.enumerated.MeetingScope;

import java.time.LocalDateTime;
import java.util.List;

public class MeetingRequest {
    @Schema(description = "Meeting type", example = "GENERAL", allowableValues = {"GENERAL", "SUBTEAM", "TEAM_GENERAL", "CUSTOM"})
    private String meetingType; // "GENERAL", "SUBTEAM", "TEAM_GENERAL", or "CUSTOM"

    @Schema(description = "Subteam name (required for SUBTEAM scope/type)", example = "SOFTWARE")
    private String subteam;     // Optional – required for SUBTEAM scope meetings

    @Schema(description = "Name of the meeting", example = "Weekly Team Sync", required = true)
    private String name;

    @Schema(description = "Custom meeting type name (for CUSTOM type)", example = "Hackathon")
    private String customTypeName;

    @Schema(description = "Custom meeting category (for CUSTOM type)", example = "Special Events")
    private String customCategory;

    @Schema(description = "Points awarded (only for CUSTOM type, defaults to 1)", example = "2")
    private Integer points;

    @Schema(description = "Scheduled start time", example = "2024-02-25T14:30:00")
    private LocalDateTime startTime;

    @Schema(description = "Meeting duration in minutes", example = "60")
    private Integer durationMinutes;

    @Schema(
            description = "Visibility scope of the meeting",
            example = "GLOBAL",
            allowableValues = {"GLOBAL", "SUBTEAM", "MULTI_SUBTEAM"},
            defaultValue = "GLOBAL"
    )
    private MeetingScope scope = MeetingScope.GLOBAL;

    @Schema(
            description = "Subteam IDs for multi-subteam meetings, or single ID for SUBTEAM scope",
            example = "[1, 2, 3]"
    )
    private List<Long> subteamIds;

    public MeetingRequest() {
    }

    public MeetingRequest(String meetingType, String subteam) {
        this.meetingType = meetingType;
        this.subteam = subteam;
    }

    public String getMeetingType() {
        return meetingType;
    }

    public void setMeetingType(String meetingType) {
        this.meetingType = meetingType;
    }

    public String getSubteam() {
        return subteam;
    }

    public void setSubteam(String subteam) {
        this.subteam = subteam;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCustomTypeName() {
        return customTypeName;
    }

    public String getCustomCategory() {
        return customCategory;
    }

    public void setCustomCategory(String customCategory) {
        this.customCategory = customCategory;
    }

    public Integer getPoints() {
        return points;
    }

    public void setPoints(Integer points) {
        this.points = points;
    }

    public MeetingScope getScope() {
        return scope;
    }

    public void setScope(MeetingScope scope) {
        this.scope = scope;
    }

    public List<Long> getSubteamIds() {
        return subteamIds;
    }

    public void setSubteamIds(List<Long> subteamIds) {
        this.subteamIds = subteamIds;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
    }

    public Integer getDurationMinutes() {
        return durationMinutes;
    }

    public void setDurationMinutes(Integer durationMinutes) {
        this.durationMinutes = durationMinutes;
    }

    @Override
    public String toString() {
        return "MeetingRequest{" +
                "meetingType='" + meetingType + '\'' +
                ", subteam='" + subteam + '\'' +
                ", name='" + name + '\'' +
                ", customTypeName='" + customTypeName + '\'' +
                ", customCategory='" + customCategory + '\'' +
                ", points=" + points +
                ", scope=" + scope +
                ", subteamIds=" + subteamIds +
                '}';
    }
}