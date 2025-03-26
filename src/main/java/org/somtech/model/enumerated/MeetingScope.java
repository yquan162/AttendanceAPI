package org.somtech.model.enumerated;

/**
 * Defines the visibility scope of a meeting
 */
public enum MeetingScope {
    GLOBAL,       // Visible to all users
    SUBTEAM,      // Visible only to members of the specified subteam
    MULTI_SUBTEAM // Visible to members of multiple specified subteams
}