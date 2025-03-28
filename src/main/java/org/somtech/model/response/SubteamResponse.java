package org.somtech.model.response;

// Remove JsonIgnoreProperties if it was only for the old List<UserInfo> members
// import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.somtech.model.entity.Subteam;
import org.springframework.data.domain.Page; // Ensure this is imported

import java.util.List; // Keep for coLeads

/**
 * Represents the detailed view of a subteam, including its members (paginated).
 */
public record SubteamResponse(
        Long id,
        String name,
        String description,
        UserInfo lead,
        List<UserInfo> coLeads, // Assuming coLeads are not paginated
        Page<UserInfo> members // CORRECT TYPE: Changed from List to Page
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
     * Constructor for SubteamResponse.
     *
     * @param subteam The Subteam entity.
     * @param coLeads List of co-lead user info.
     * @param membersPage The Page object containing member user info and pagination details.
     */
    // Constructor now directly uses the Page object passed in
    public SubteamResponse(Subteam subteam, List<UserInfo> coLeads, Page<UserInfo> membersPage) {
        this(
                subteam.getId(),
                subteam.getName(),
                subteam.getDescription(),
                subteam.getLead() != null ?
                        new UserInfo(subteam.getLead().getId(), subteam.getLead().getUsername(),
                                subteam.getLead().getRealName(), subteam.getLead().getEmail()) : null,
                coLeads,
                membersPage // CORRECT ASSIGNMENT: Assign the whole Page object
        );
    }
}