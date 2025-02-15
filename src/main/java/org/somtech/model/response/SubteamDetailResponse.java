package org.somtech.model.response;

import java.util.List;

public record SubteamDetailResponse(
        SubteamResponse subteam,
        List<SubtaskResponse> subtasks
) {}