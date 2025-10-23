package org.somtech.model.response;

import org.somtech.model.entity.Project;
import org.springframework.data.domain.Page;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Response DTO for Project with managers and optionally teams
 */
public record ProjectResponse(
        Long id,
        String name,
        String description,
        List<UserInfo> managers,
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
     * Constructor from Project entity
     */
    public ProjectResponse(Project project, List<UserInfo> managers) {
        this(
                project.getId(),
                project.getName(),
                project.getDescription(),
                managers,
                project.getCreatedAt()
        );
    }
}
