package org.somtech.repository;

import org.somtech.model.entity.SubtaskAssignee;
import org.somtech.model.entity.SubtaskAssigneeId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SubtaskAssigneeRepository extends JpaRepository<SubtaskAssignee, SubtaskAssigneeId> {

    @Query("SELECT sa FROM SubtaskAssignee sa WHERE sa.subtask.id = :subtaskId")
    List<SubtaskAssignee> findBySubtaskId(@Param("subtaskId") Long subtaskId);

    @Query("SELECT sa FROM SubtaskAssignee sa WHERE sa.assignee.id = :userId")
    Page<SubtaskAssignee> findByAssigneeId(@Param("userId") Long userId, Pageable pageable);

    @Query("SELECT CASE WHEN COUNT(sa) > 0 THEN true ELSE false END FROM SubtaskAssignee sa " +
            "WHERE sa.subtask.id = :subtaskId AND sa.assignee.id = :userId")
    boolean existsBySubtaskIdAndAssigneeId(
            @Param("subtaskId") Long subtaskId,
            @Param("userId") Long userId
    );
    @Modifying
    @Query("DELETE FROM SubtaskAssignee sa WHERE sa.subtask.id = :subtaskId")
    int deleteBySubtaskId(@Param("subtaskId") Long subtaskId);

    @Query("SELECT sa FROM SubtaskAssignee sa " +
            "JOIN FETCH sa.assignee " +
            "JOIN FETCH sa.assignedBy " +
            "WHERE sa.subtask.id = :subtaskId")
    List<SubtaskAssignee> findBySubtaskIdWithUsers(@Param("subtaskId") Long subtaskId);
    @Modifying
    @Query("DELETE FROM SubtaskAssignee sa WHERE sa.assignee.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);
}