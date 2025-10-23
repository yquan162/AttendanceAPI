package org.somtech.model.response;

import org.somtech.model.entity.Team;
import org.springframework.data.domain.Page;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Response DTO for Team with lead, co-leads, and members
 */
public record TeamResponse(
        Long id,
        String name,
        String description,
        UserInfo lead,
        ProjectInfo project,
        List<UserInfo> coLeads,
        Page<UserInfo> members,
        LocalDateTime createdAt
) {
    /**
     * Basic user information for the response
     */
    public record UserInfo(
            Long id,
            String username,
            String realName,
            String email
    ) {}

    /**
     * Basic project information for the response
     */
    public record ProjectInfo(
            Long id,
            String name
    ) {}

    /**
     * Constructor from Team entity
     */
    public TeamResponse(Team team, List<UserInfo> coLeads, Page<UserInfo> membersPage) {
        this(
                team.getId(),
                team.getName(),
                team.getDescription(),
                team.getLead() != null ?
                        new UserInfo(team.getLead().getId(), team.getLead().getUsername(),
                                team.getLead().getRealName(), team.getLead().getEmail()) : null,
                team.getProject() != null ?
                        new ProjectInfo(team.getProject().getId(), team.getProject().getName()) : null,
                coLeads,
                membersPage,
                team.getCreatedAt()
        );
    }
}
