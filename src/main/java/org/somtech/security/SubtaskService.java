package org.somtech.security;

import jakarta.transaction.Transactional;
import org.somtech.model.entity.Subtask;
import org.somtech.model.entity.SubtaskAssignee;
import org.somtech.model.entity.User;
import org.somtech.repository.SubtaskAssigneeRepository;
import org.somtech.repository.SubtaskRepository;
import org.somtech.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional
public class SubtaskService {
    private final SubtaskRepository subtaskRepository;
    private final UserRepository userRepository;
    private final SubtaskAssigneeRepository subtaskAssigneeRepository;

    @Autowired
    public SubtaskService(SubtaskRepository subtaskRepository,
                          UserRepository userRepository,
                          SubtaskAssigneeRepository subtaskAssigneeRepository) {
        this.subtaskRepository = subtaskRepository;
        this.userRepository = userRepository;
        this.subtaskAssigneeRepository = subtaskAssigneeRepository;
    }

    @Transactional
    public Subtask assignUsers(Long taskId, List<Long> userIds, String assignedByUsername) {
        subtaskAssigneeRepository.deleteBySubtaskId(taskId);
        subtaskRepository.flush(); // Force immediate deletion

        Subtask subtask = subtaskRepository.findById(taskId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subtask not found"));

        User assignedBy = userRepository.findByUsername(assignedByUsername)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        // Clear existing assignees
        subtaskAssigneeRepository.deleteBySubtaskId(taskId);

        // Add new assignees
        List<SubtaskAssignee> newAssignees = userIds.stream()
                .map(userId -> {
                    User assignee = userRepository.findById(userId)
                            .orElseThrow(() -> new ResponseStatusException(
                                    HttpStatus.NOT_FOUND,
                                    "User not found with ID: " + userId));

                    SubtaskAssignee assigneeEntity = new SubtaskAssignee();
                    assigneeEntity.setSubtask(subtask);
                    assigneeEntity.setAssignee(assignee);
                    assigneeEntity.setAssignedBy(assignedBy);
                    assigneeEntity.setAssignedAt(LocalDateTime.now());

                    return assigneeEntity;
                })
                .collect(Collectors.toList());

        subtaskAssigneeRepository.saveAll(newAssignees);

        return subtaskRepository.findById(taskId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}