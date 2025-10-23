package org.somtech.model.response;

import org.somtech.model.entity.Subteam;
import org.springframework.data.domain.Page;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Represents the detailed view of a subteam, including its members (paginated) and parent team.
 */
public record SubteamResponse(
        Long id,
        String name,
        String description,
        UserInfo lead,
        TeamInfo team,
        List<UserInfo> coLeads,
        Page<UserInfo> members,
        LocalDateTime createdAt
) {
    /**
     * Represents basic user information for the response.
     */
    public record UserInfo(
            Long id,
            String username,
            String realName,
            String email
    ) {}

    /**
     * Represents basic team information for the response.
     */
    public record TeamInfo(
            Long id,
            String name
    ) {}

    /**
     * Constructor for SubteamResponse.
     *
     * @param subteam The Subteam entity.
     * @param coLeads List of co-lead user info.
     * @param membersPage The Page object containing member user info and pagination details.
     */
    public SubteamResponse(Subteam subteam, List<UserInfo> coLeads, Page<UserInfo> membersPage) {
        this(
                subteam.getId(),
                subteam.getName(),
                subteam.getDescription(),
                subteam.getLead() != null ?
                        new UserInfo(subteam.getLead().getId(), subteam.getLead().getUsername(),
                                subteam.getLead().getRealName(), subteam.getLead().getEmail()) : null,
                subteam.getTeam() != null ?
                        new TeamInfo(subteam.getTeam().getId(), subteam.getTeam().getName()) : null,
                coLeads,
                membersPage,
                subteam.getCreatedAt()
        );
    }
}
