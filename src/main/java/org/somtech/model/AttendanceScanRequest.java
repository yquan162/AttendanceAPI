package org.somtech.model;

public class AttendanceScanRequest {
    private String token;

    public AttendanceScanRequest() {
    }

    public AttendanceScanRequest(String token) {
        this.token = token;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }
}
