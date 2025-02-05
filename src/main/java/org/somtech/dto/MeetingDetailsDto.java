package org.somtech.dto;

import org.somtech.model.Meeting;
import java.util.List;

public class MeetingDetailsDto extends MeetingDto {
    private List<AttendanceDto> attendances;
    private int totalPoints;

    public MeetingDetailsDto(Meeting meeting, List<AttendanceDto> attendances, int totalPoints) {
        super(meeting);
        this.attendances = attendances;
        this.totalPoints = totalPoints;
    }

    // Getters and Setters
    public List<AttendanceDto> getAttendances() { return attendances; }
    public void setAttendances(List<AttendanceDto> attendances) { this.attendances = attendances; }
    public int getTotalPoints() { return totalPoints; }
    public void setTotalPoints(int totalPoints) { this.totalPoints = totalPoints; }
}