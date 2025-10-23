package org.somtech.model.response;

import org.springframework.data.domain.Page;

/**
 * Detailed project response including teams
 */
public record ProjectDetailResponse(
        ProjectResponse project,
        Page<TeamResponse> teams
) {}
