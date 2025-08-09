package org.somtech.repository;

import org.somtech.model.entity.SubtaskReminder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

public interface SubtaskReminderRepository extends JpaRepository<SubtaskReminder, Long> {
    @Query("SELECT CASE WHEN COUNT(sr) > 0 THEN true ELSE false END FROM SubtaskReminder sr " +
            "WHERE sr.subtask.id = :subtaskId AND sr.reminderType = :reminderType")
    boolean hasReminderBeenSent(@Param("subtaskId") Long subtaskId,
                                @Param("reminderType") SubtaskReminder.ReminderType reminderType);

    @Query("SELECT sr.user.id FROM SubtaskReminder sr WHERE sr.subtask.id = :subtaskId AND sr.reminderType = :reminderType")
    Set<Long> findUserIdsWithReminder(@Param("subtaskId") Long subtaskId, @Param("reminderType") SubtaskReminder.ReminderType reminderType);

    default boolean hasReminderBeenSentToAllAssignees(Long subtaskId, SubtaskReminder.ReminderType reminderType, Set<Long> currentAssigneeIds) {
        if (currentAssigneeIds.isEmpty()) {
            return true;
        }
        Set<Long> usersWithReminder = findUserIdsWithReminder(subtaskId, reminderType);
        return usersWithReminder.containsAll(currentAssigneeIds);
    }

    void deleteBySubtaskId(Long subtaskId);

    @Transactional
    void deleteBySubtaskIdAndUserId(Long subtaskId, Long userId);

    @Query("SELECT COUNT(sr) > 0 FROM SubtaskReminder sr WHERE sr.subtask.id = :subtaskId AND sr.reminderType = :reminderType")
    boolean existsBySubtaskAndReminderType(@Param("subtaskId") Long subtaskId,
                                           @Param("reminderType") SubtaskReminder.ReminderType reminderType);

    @Modifying
    @Transactional
    @Query("DELETE FROM SubtaskReminder sr WHERE sr.subtask.id = :subtaskId AND sr.reminderType = :reminderType")
    int deleteBySubtaskIdAndReminderType(@Param("subtaskId") Long subtaskId,
                                         @Param("reminderType") SubtaskReminder.ReminderType reminderType);
}