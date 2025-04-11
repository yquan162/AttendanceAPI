package org.somtech.model.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "subtask_reminder")
@Data
@NoArgsConstructor
public class SubtaskReminder {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "subtask_id", nullable = false)
    private Subtask subtask;

    @Enumerated(EnumType.STRING)
    @Column(name = "reminder_type", nullable = false)
    private ReminderType reminderType;

    @Column(name = "sent_at", nullable = false)
    private LocalDateTime sentAt;

    public enum ReminderType {
        ONE_DAY, SIX_HOURS, ONE_HOUR
    }

    public SubtaskReminder(Subtask subtask, ReminderType reminderType) {
        this.subtask = subtask;
        this.reminderType = reminderType;
        this.sentAt = LocalDateTime.now();
    }
}