package org.somtech.repository;

import org.somtech.model.entity.Subtask;
import org.somtech.model.entity.SubtaskReminder;
import org.somtech.model.enumerated.SubtaskStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface SubtaskRepository extends JpaRepository<Subtask, Long> {

    @EntityGraph(value = "Subtask.assignees", type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT DISTINCT s FROM Subtask s LEFT JOIN s.assignees a WHERE s.subteam.id = :subteamId")
    Page<Subtask> findBySubteamId(@Param("subteamId") Long subteamId, Pageable pageable);

    @Query("SELECT DISTINCT s FROM Subtask s " +
            "LEFT JOIN s.assignees a " +
            "WHERE s.subteam.id = :subteamId " +
            "AND (:status IS NULL OR s.status = :status) " +
            "AND (:assigneeId IS NULL OR a.assignee.id = :assigneeId)")
    @EntityGraph(value = "Subtask.assignees", type = EntityGraph.EntityGraphType.FETCH)
    Page<Subtask> findBySubteamIdAndFilters(
            @Param("subteamId") Long subteamId,
            @Param("status") SubtaskStatus status,
            @Param("assigneeId") Long assigneeId,
            Pageable pageable
    );

    @Query("SELECT DISTINCT s FROM Subtask s " +
            "JOIN s.assignees a " +
            "WHERE a.assignee.id = :userId")
    @EntityGraph(value = "Subtask.assignees", type = EntityGraph.EntityGraphType.FETCH)
    Page<Subtask> findByAssigneeId(@Param("userId") Long userId, Pageable pageable);

    @EntityGraph(value = "Subtask.assignees", type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT DISTINCT s FROM Subtask s " +
            "WHERE s.createdBy.id = :userId")
    Page<Subtask> findByCreatedById(@Param("userId") Long userId, Pageable pageable);

    // Non-paginated methods (if needed)
    @EntityGraph(value = "Subtask.assignees", type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT DISTINCT s FROM Subtask s LEFT JOIN s.assignees a WHERE s.subteam.id = :subteamId")
    List<Subtask> findBySubteamId(@Param("subteamId") Long subteamId);

    @Query("SELECT CASE WHEN COUNT(s) > 0 THEN true ELSE false END FROM Subtask s " +
            "JOIN s.assignees a " +
            "WHERE s.id = :subtaskId AND a.assignee.id = :userId")
    @EntityGraph(value = "Subtask.assignees", type = EntityGraph.EntityGraphType.FETCH)
    boolean hasAssignee(@Param("subtaskId") Long subtaskId, @Param("userId") Long userId);
    // Add this new method
    @Query("SELECT DISTINCT s FROM Subtask s " +
            "LEFT JOIN FETCH s.assignees a " +
            "LEFT JOIN FETCH a.assignee " +
            "LEFT JOIN FETCH a.assignedBy " +
            "WHERE s.id = :id")
    Optional<Subtask> findByIdWithAssignees(@Param("id") Long id);
    @Query("SELECT DISTINCT s FROM Subtask s " +
            "JOIN FETCH s.assignees a " +
            "JOIN FETCH a.assignee " +
            "JOIN FETCH a.assignedBy " +
            "JOIN FETCH s.subteam " +
            "JOIN FETCH s.createdBy " +
            "WHERE a.assignee.id = :userId")
    @EntityGraph(value = "Subtask.assignees", type = EntityGraph.EntityGraphType.FETCH)
    List<Subtask> findAllByAssigneeId(@Param("userId") Long userId);

    @Query("SELECT sa.assignee.id FROM SubtaskAssignee sa WHERE sa.subtask.id = :subtaskId")
    @EntityGraph(value = "Subtask.assignees", type = EntityGraph.EntityGraphType.FETCH)
    List<Long> findAssigneeIdsBySubtaskId(@Param("subtaskId") Long subtaskId);

    @Query("SELECT s FROM Subtask s " +
            "WHERE s.dueDate > :now AND s.dueDate <= :maxTime " +
            "ORDER BY s.dueDate ASC")
    List<Subtask> findTasksDueBetween(@Param("now") LocalDateTime now,
                                      @Param("maxTime") LocalDateTime maxTime);

    @Query("SELECT s FROM Subtask s WHERE s.status = 'DONE' AND NOT EXISTS " +
            "(SELECT sr FROM SubtaskReminder sr WHERE sr.subtask.id = s.id AND sr.reminderType = 'COMPLETE')")
    List<Subtask> findCompletedTasksWithoutCompletionEmails();
}