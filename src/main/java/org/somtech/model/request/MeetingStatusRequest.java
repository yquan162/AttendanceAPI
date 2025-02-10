package org.somtech.model.request;

public class MeetingStatusRequest {
    private boolean active;

    public MeetingStatusRequest() {
    }

    public MeetingStatusRequest(boolean active) {
        this.active = active;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}