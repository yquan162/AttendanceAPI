package org.somtech.model.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class MeetingRequest {
    private String meetingType; // "GENERAL", "SUBTEAM", or "TEAM_GENERAL"
    private String subteam;     // Optional – required for SUBTEAM meetings
    private String name;
    private String customTypeName;
    private String customCategory;
    @Schema(description = "Points awarded (only for CUSTOM type, defaults to 1)")
    private Integer points;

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

    public String getName() { return name; }

    public void setName(String name) { this.name = name; }

    public String getCustomTypeName() { return customTypeName; }

    public String getCustomCategory() { return customCategory; }

    public void setCustomCategory(String customCategory) { this.customCategory = customCategory; }

    public Integer getPoints() { return points; }

    public void setPoints(Integer points) { this.points = points; }
}
