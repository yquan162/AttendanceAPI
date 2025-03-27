package org.somtech.model.response;

import org.somtech.model.entity.Subtask;
import org.somtech.model.enumerated.SubtaskStatus;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public record SubtaskResponse(
        Long id,
        Long subteamId,
        String title,
        String description,
        SubtaskStatus status,
        LocalDateTime dueDate,
        String subteamName,
        List<AssigneeInfo> assignees,
        String creator,
        LocalDateTime createdAt
) {
    public record AssigneeInfo(
            Long userId,
            String username,
            String realName,
            String email,
            LocalDateTime assignedAt,
            String assignedBy
    ) {}

    public SubtaskResponse(Subtask subtask) {
        this(
                subtask.getId(),
                subtask.getSubteam().getId(),
                subtask.getTitle(),
                subtask.getDescription(),
                subtask.getStatus(),
                subtask.getDueDate(),
                subtask.getSubteam().getName(),
                // Create a copy of the collection to avoid ConcurrentModificationException
                Collections.synchronizedList(new ArrayList<>(subtask.getSubtaskAssignees())).stream()
                        .map(sa -> new AssigneeInfo(
                                sa.getAssignee().getId(),
                                sa.getAssignee().getUsername(),
                                sa.getAssignee().getRealName(),
                                sa.getAssignee().getEmail(),
                                sa.getAssignedAt(),
                                sa.getAssignedBy().getUsername()
                        ))
                        .collect(Collectors.toList()),
                subtask.getCreatedBy().getUsername(),
                subtask.getCreatedAt()
        );
    }
}
