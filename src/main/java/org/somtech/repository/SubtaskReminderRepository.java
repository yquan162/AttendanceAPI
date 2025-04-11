package org.somtech.repository;

import org.somtech.model.entity.SubtaskReminder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SubtaskReminderRepository extends JpaRepository<SubtaskReminder, Long> {
    @Query("SELECT CASE WHEN COUNT(sr) > 0 THEN true ELSE false END FROM SubtaskReminder sr " +
            "WHERE sr.subtask.id = :subtaskId AND sr.reminderType = :reminderType")
    boolean hasReminderBeenSent(@Param("subtaskId") Long subtaskId,
                                @Param("reminderType") SubtaskReminder.ReminderType reminderType);
}