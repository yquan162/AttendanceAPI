package org.somtech.model.response;

import org.somtech.model.entity.Subteam;
import org.somtech.model.entity.SubteamMember;
import org.springframework.data.domain.Page;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public record SubteamResponse(
        Long id,
        String name,
        String description,
        UserInfo lead,
        List<UserInfo> coLeads,
        Page<UserInfo> members
) {
    public record UserInfo(
            Long id,
            String username,
            String realName,
            String email
    ) {}

    public SubteamResponse(Subteam subteam, List<UserInfo> coLeads, Page<UserInfo> members) {
        this(
                subteam.getId(),
                subteam.getName(),
                subteam.getDescription(),
                subteam.getLead() != null ?
                        new UserInfo(subteam.getLead().getId(), subteam.getLead().getUsername(), subteam.getLead().getRealName(), subteam.getLead().getEmail()) : null,
                coLeads,
                members
        );
    }
}
