package org.somtech.model.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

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

    @ManyToOne
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "reminder_type", nullable = false)
    private ReminderType reminderType;

    @Column(name = "sent_at", nullable = false)
    private LocalDateTime sentAt;

    public enum ReminderType {
        TWO_DAY, ONE_DAY, SIX_HOURS, ONE_HOUR, DUE, OVERDUE, COMPLETE
    }

    public SubtaskReminder(Subtask subtask, User user, ReminderType reminderType) {
        this.subtask = subtask;
        this.user = user;
        this.reminderType = reminderType;
        this.sentAt = LocalDateTime.now(ZoneOffset.UTC);
    }
}