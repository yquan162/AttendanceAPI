package org.somtech.model;

public class MeetingResponse {
    private Long meetingId;
    private String token;
    private String qrCodeImage; // Base64-encoded PNG

    public MeetingResponse() {
    }

    public MeetingResponse(Long meetingId, String token, String qrCodeImage) {
        this.meetingId = meetingId;
        this.token = token;
        this.qrCodeImage = qrCodeImage;
    }

    public Long getMeetingId() {
        return meetingId;
    }

    public String getToken() {
        return token;
    }

    public String getQrCodeImage() {
        return qrCodeImage;
    }
}
