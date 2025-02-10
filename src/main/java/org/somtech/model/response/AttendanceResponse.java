package org.somtech.model.response;

public class AttendanceResponse {
    private String message;

    public AttendanceResponse() {
    }

    public AttendanceResponse(String message) {
        this.message = message;
    }

    public String getMessage() {
        return message;
    }
}
