package org.somtech.model.response;

public class MeetingResponse {
    private Long meetingId;
    private String token;
    private String qrCodeImage; // Base64-encoded PNG
    private String name;

    public MeetingResponse() {
    }

    public MeetingResponse(Long meetingId, String token, String qrCodeImage, String name) {
        this.meetingId = meetingId;
        this.token = token;
        this.qrCodeImage = qrCodeImage;
        this.name = name;      // <-- Added to constructor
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

    public String getName() { return name; }
}
