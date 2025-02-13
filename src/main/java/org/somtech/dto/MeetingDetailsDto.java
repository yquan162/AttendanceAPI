package org.somtech.dto;

import org.somtech.model.Meeting;
import java.util.List;

public class MeetingDetailsDto{
    private MeetingDto meeting;
    private List<AttendanceDto> attendances;
    private int totalPoints;

    public MeetingDetailsDto(MeetingDto meeting,
                             List<AttendanceDto> attendances,
                             int totalPoints) {
        this.meeting = meeting;
        this.attendances = attendances;
        this.totalPoints = totalPoints;
    }

    // Getters and Setters
    public List<AttendanceDto> getAttendances() { return attendances; }
    public void setAttendances(List<AttendanceDto> attendances) { this.attendances = attendances; }
    public int getTotalPoints() { return totalPoints; }
    public void setTotalPoints(int totalPoints) { this.totalPoints = totalPoints; }
    public String getQrCodeImage() {
        return meeting.getQrCodeImage();
    }

    public Long getId() {
        return meeting.getId();
    }
}