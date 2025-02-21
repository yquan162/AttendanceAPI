package org.somtech.model.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Entity
@Table(name = "subtask_assignee")
@Data
public class SubtaskAssignee {
    @EmbeddedId
    private SubtaskAssigneeId id = new SubtaskAssigneeId();

    @ManyToOne
    @MapsId("subtaskId")
    @JoinColumn(name = "subtask_id")
    private Subtask subtask;

    @ManyToOne
    @MapsId("userId")
    @JoinColumn(name = "user_id")
    private User assignee;

    @Column(name = "assigned_at")
    private LocalDateTime assignedAt;

    @ManyToOne
    @JoinColumn(name = "assigned_by")
    private User assignedBy;
}
