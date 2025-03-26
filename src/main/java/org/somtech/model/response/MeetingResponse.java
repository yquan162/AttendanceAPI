package org.somtech.model.response;

import org.somtech.model.enumerated.MeetingScope;

import java.util.List;

public class MeetingResponse {
    private Long meetingId;
    private String token;
    private String qrCodeImage;
    private String name;
    private String type;
    private String customType;
    private String customCategory;
    private int points;
    private MeetingScope scope;
    private List<SubteamInfo> subteams;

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

    public MeetingResponse(Long meetingId, String token, String qrCodeImage,
                           String name, String type, String customType,
                           String customCategory, int points, MeetingScope scope,
                           List<SubteamInfo> subteams) {
        this(meetingId, token, qrCodeImage, name, type, customType, customCategory, points);
        this.scope = scope;
        this.subteams = subteams;
        System.out.println("Created MeetingResponse with scope: " + scope + ", type: " + type);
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

    public MeetingScope getScope() {
        return scope;
    }

    public void setScope(MeetingScope scope) {
        this.scope = scope;
    }

    public List<SubteamInfo> getSubteams() {
        return subteams;
    }

    public void setSubteams(List<SubteamInfo> subteams) {
        this.subteams = subteams;
    }

    // Static nested class for subteam info
    public static class SubteamInfo {
        private Long id;
        private String name;

        public SubteamInfo(Long id, String name) {
            this.id = id;
            this.name = name;
        }

        public Long getId() {
            return id;
        }

        public String getName() {
            return name;
        }
    }
}