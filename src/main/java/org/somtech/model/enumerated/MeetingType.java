package org.somtech.model.enumerated;

public enum MeetingType {
    GENERAL, SUBTEAM, TEAM_GENERAL, CUSTOM;

    public static MeetingType fromString(String value) {
        try {
            System.out.println("Attempting to parse meeting type: " + value);
            return MeetingType.valueOf(value.toUpperCase());
        } catch (IllegalArgumentException e) {
            System.out.println("Failed to parse meeting type: " + value + ", error: " + e.getMessage());
            return CUSTOM;
        }
    }
}

