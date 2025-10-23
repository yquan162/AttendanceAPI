package org.somtech.model.entity;

/**
 * Enum to track how a member was added to a project.
 * - DIRECT: Manually added directly to the project
 * - TEAM: Auto-added because they joined a team in the project
 * - SUBTEAM: Auto-added because they joined a subteam in a team in the project
 */
public enum ProjectMemberSource {
    DIRECT,
    TEAM,
    SUBTEAM
}
