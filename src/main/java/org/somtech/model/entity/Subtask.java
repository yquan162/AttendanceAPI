package org.somtech.model.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.somtech.model.enumerated.SubtaskStatus;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Entity
public class Subtask {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String title;
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SubtaskStatus status = SubtaskStatus.TODO;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "due_date")
    private LocalDateTime dueDate;

    @ManyToOne
    @JoinColumn(name = "subteam_id", nullable = false)
    private Subteam subteam;

    @OneToMany(mappedBy = "subtask",
            cascade = CascadeType.ALL,
            orphanRemoval = true,
            fetch = FetchType.LAZY)
    private Set<SubtaskAssignee> assignees = new HashSet<>();

    @ManyToOne
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    // Add methods to manage assignees
    public void addAssignee(User assignee, User assignedBy) {
        SubtaskAssignee subtaskAssignee = new SubtaskAssignee();
        SubtaskAssigneeId id = new SubtaskAssigneeId();
        id.setSubtaskId(this.id);
        id.setUserId(assignee.getId());

        subtaskAssignee.setId(id);
        subtaskAssignee.setSubtask(this);
        subtaskAssignee.setAssignee(assignee);
        subtaskAssignee.setAssignedBy(assignedBy);
        subtaskAssignee.setAssignedAt(LocalDateTime.now());

        assignees.add(subtaskAssignee);
    }

    public void removeAssignee(User assignee) {
        assignees.removeIf(subtaskAssignee ->
                subtaskAssignee.getAssignee().getId().equals(assignee.getId()));
    }
    public Set<User> getAssignees() {
        return assignees.stream()
                .map(SubtaskAssignee::getAssignee)
                .collect(Collectors.toSet());
    }
    public Set<SubtaskAssignee> getSubtaskAssignees() {
        return this.assignees;
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}