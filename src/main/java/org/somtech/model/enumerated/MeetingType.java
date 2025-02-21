package org.somtech.model.enumerated;

public enum MeetingType {
    GENERAL, SUBTEAM, TEAM_GENERAL, CUSTOM;

    public static MeetingType fromString(String value) {
        try {
            return MeetingType.valueOf(value.toUpperCase());
        } catch (IllegalArgumentException e) {
            return CUSTOM;
        }
    }
}

