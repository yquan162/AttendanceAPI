package org.somtech.model.request;

public class MeetingRequest {
    private String meetingType; // "GENERAL", "SUBTEAM", or "TEAM_GENERAL"
    private String subteam;     // Optional – required for SUBTEAM meetings
    private String name;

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
}
