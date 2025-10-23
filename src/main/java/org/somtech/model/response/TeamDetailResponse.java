package org.somtech.model.response;

import org.springframework.data.domain.Page;

/**
 * Detailed team response including subteams
 */
public record TeamDetailResponse(
        TeamResponse team,
        Page<SubteamResponse> subteams
) {}
