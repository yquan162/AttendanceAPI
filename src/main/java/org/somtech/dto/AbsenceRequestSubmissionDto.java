package org.somtech.dto;

public class AbsenceRequestSubmissionDto {
    private String meetingToken;
    private String reason;

    // Getters and Setters
    public String getMeetingToken() { return meetingToken; }
    public void setMeetingToken(String meetingToken) { this.meetingToken = meetingToken; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}