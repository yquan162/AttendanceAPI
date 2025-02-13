package org.somtech.model.response;

public class MeetingResponse {
    private Long meetingId;
    private String token;
    private String qrCodeImage;
    private String name;
    private String type;
    private String customType;
    private String customCategory;
    private int points;

    public MeetingResponse() {
    }

    public MeetingResponse(Long meetingId, String token, String qrCodeImage,
                           String name, String type, String customType,
                           String customCategory, int points) {
        this.meetingId = meetingId;
        this.token = token;
        this.qrCodeImage = qrCodeImage;
        this.name = name;
        this.type = type;
        this.customType = customType;
        this.customCategory = customCategory;
        this.points = points;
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

    public String getType() { return type; }

    public String getCustomType() { return customType; }

    public String getCustomCategory() { return customCategory; }

    public int getPoints() {
        return points;
    }
}
