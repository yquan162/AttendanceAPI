package org.somtech.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.somtech.model.entity.*;
import org.somtech.model.enumerated.SubtaskStatus;
import org.somtech.model.request.SubtaskRequest;
import org.somtech.model.request.UpdateSubtaskDatesRequest;
import org.somtech.model.request.UpdateSubtaskStatusRequest;
import org.somtech.model.response.PaginatedResponse;
import org.somtech.model.response.SubtaskResponse;
import org.somtech.repository.*;
import org.somtech.security.RequiresAccessLevel;
import org.somtech.service.SubtaskService;
import org.somtech.service.CacheService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

@RestController
@Tag(name = "Subtask", description = "Subtask management operations")
@RequiresAccessLevel({0, 1, 2, 6})
public class SubtaskController {
    private static final Logger LOGGER = Logger.getLogger(SubtaskController.class.getName());

    private final SubtaskRepository subtaskRepository;
    private final SubteamRepository subteamRepository;
    private final UserRepository userRepository;
    private final SubtaskAssigneeRepository subtaskAssigneeRepository;
    private final SubtaskReminderRepository subtaskReminderRepository;
    private final SubtaskService subtaskService;
    private final CacheService cacheService;

    @Autowired
    public SubtaskController(
            SubtaskRepository subtaskRepository,
            SubteamRepository subteamRepository,
            UserRepository userRepository,
            SubtaskAssigneeRepository subtaskAssigneeRepository,
            SubtaskReminderRepository subtaskReminderRepository,
            SubtaskService subtaskService,
            CacheService cacheService) {
        this.subtaskRepository = subtaskRepository;
        this.subteamRepository = subteamRepository;
        this.userRepository = userRepository;
        this.subtaskAssigneeRepository = subtaskAssigneeRepository;
        this.subtaskReminderRepository = subtaskReminderRepository;
        this.subtaskService = subtaskService;
        this.cacheService = cacheService;
    }

    @PostMapping("/api/v1/subteams/{subteamId}/tasks")
    @Operation(summary = "Create a new subtask")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Subtask created successfully"),
            @ApiResponse(responseCode = "404", description = "Subteam not found")
    })
    @RequiresAccessLevel(3)
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<SubtaskResponse> createSubtask(
            @PathVariable Long subteamId,
            @Valid @RequestBody SubtaskRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {

        Subteam subteam = subteamRepository.findById(subteamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subteam not found"));
        User creator = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        Subtask subtask = new Subtask();
        subtask.setTitle(request.title());
        subtask.setDescription(request.description());
        subtask.setDueDate(request.dueDate());
        subtask.setStatus(SubtaskStatus.TODO);
        subtask.setSubteam(subteam);
        subtask.setCreatedBy(creator);
        subtask.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));

        Subtask savedSubtask = subtaskRepository.save(subtask);

        cacheService.evictCacheEntry("userProfile", creator.getId().toString());

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new SubtaskResponse(savedSubtask));
    }

    @GetMapping("/api/v1/subteams/{subteamId}/tasks")
    @Operation(
            summary = "List all tasks in subteam",
            description = "Retrieve paginated list of all tasks in a specific subteam",
            tags = {"Subtask"}
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Tasks retrieved successfully"),
            @ApiResponse(responseCode = "404", description = "Subteam not found")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel(4)
    public ResponseEntity<PaginatedResponse<SubtaskResponse>> getSubtasksBySubteam(
            @Parameter(description = "Subteam ID", example = "1")
            @PathVariable Long subteamId,

            @Parameter(description = "Page number (0-based)", example = "0")
            @RequestParam(defaultValue = "0") int page,

            @Parameter(description = "Items per page", example = "10")
            @RequestParam(defaultValue = "10") int size,

            @Parameter(description = "Sort field,direction", example = "createdAt,desc")
            @RequestParam(defaultValue = "createdAt,desc") String sort) {

        Pageable pageable = PageRequest.of(page, size,
                Sort.by(Sort.Direction.fromString(sort.split(",")[1]), sort.split(",")[0]));

        Page<Subtask> tasksPage = subtaskRepository.findBySubteamId(subteamId, pageable);

        List<SubtaskResponse> content = tasksPage.getContent()
                .stream()
                .map(SubtaskResponse::new)
                .toList();

        return ResponseEntity.ok(new PaginatedResponse<>(tasksPage, content, null));
    }

    @PutMapping("/api/v1/tasks/{taskId}/assign")
    @Operation(summary = "Assign subtask to user")
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel(3)
    public ResponseEntity<SubtaskResponse> assignUsers(
            @PathVariable Long taskId,
            @RequestBody List<Long> userIds,
            @AuthenticationPrincipal UserDetails userDetails) {

        Subtask subtask = subtaskService.assignUsers(taskId, userIds, userDetails.getUsername());

        // Clear caches
        cacheService.clearCache("subteamTasks");
        cacheService.clearCache("userTasks");

        // ADDED: Clear user profile caches for all assigned users
        for (Long userId : userIds) {
            cacheService.evictCacheEntry("userProfile", userId.toString());
        }

        return ResponseEntity.ok(new SubtaskResponse(subtask));
    }


    @PatchMapping("/api/v1/tasks/{taskId}/status")
    @Operation(summary = "Update subtask status")
    @RequiresAccessLevel(3)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Status updated successfully"),
            @ApiResponse(responseCode = "404", description = "Subtask not found")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<SubtaskResponse> updateStatus(
            @PathVariable Long taskId,
            @Valid @RequestBody UpdateSubtaskStatusRequest request) {

        Subtask subtask = subtaskRepository.findById(taskId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subtask not found"));

        // Store the old status to check for status changes
        SubtaskStatus oldStatus = subtask.getStatus();
        SubtaskStatus newStatus = request.status();

        // Handle completion email cleanup if changing from DONE to any other status
        if (oldStatus == SubtaskStatus.DONE && newStatus != SubtaskStatus.DONE) {
            LOGGER.log(Level.INFO, "Task status changed from DONE to " + newStatus +
                    " for task: " + taskId + ". Removing completion email records.");

            // Remove any completion email records for this task
            int deletedRecords = subtaskReminderRepository.deleteBySubtaskIdAndReminderType(
                    taskId, SubtaskReminder.ReminderType.COMPLETE);

            LOGGER.log(Level.INFO, "Deleted " + deletedRecords +
                    " completion email records for task: " + taskId);
        }

        subtask.setStatus(newStatus);

        // Update the updatedAt timestamp if you have this field
        // subtask.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));

        Subtask updated = subtaskRepository.save(subtask);

        // Clear caches
        cacheService.clearCache("subteamTasks");
        cacheService.clearCache("userTasks");

        // ADDED: Clear user profile caches for all assignees
        List<Long> assigneeIds = subtaskRepository.findAssigneeIdsBySubtaskId(taskId);
        for (Long assigneeId : assigneeIds) {
            cacheService.evictCacheEntry("userProfile", assigneeId.toString());
        }

        return ResponseEntity.ok(new SubtaskResponse(updated));
    }

    @DeleteMapping("/api/v1/tasks/{taskId}")
    @Operation(summary = "Delete subtask")
    @RequiresAccessLevel(3)
    @SecurityRequirement(name = "Bearer Authentication")
    @Transactional
    public ResponseEntity<Void> deleteSubtask(@PathVariable Long taskId) {
        if (!subtaskRepository.existsById(taskId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Subtask not found");
        }

        Subtask subtask = subtaskRepository.findById(taskId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subtask not found"));

        List<Long> assigneeIds = subtaskRepository.findAssigneeIdsBySubtaskId(taskId);

        subtaskReminderRepository.deleteBySubtaskId(taskId);

        subtaskRepository.deleteById(taskId);

        cacheService.clearCache("subteamTasks");
        cacheService.clearCache("userTasks");

        for (Long assigneeId : assigneeIds) {
            cacheService.evictCacheEntry("userProfile", assigneeId.toString());
        }

        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/v1/tasks/{taskId}")
    @Operation(summary = "Get subtask details")
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel(4)
    public ResponseEntity<SubtaskResponse> getSubtask(@PathVariable Long taskId) {
        Subtask subtask = subtaskRepository.findById(taskId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subtask not found"));
        return ResponseEntity.ok(new SubtaskResponse(subtask));
    }

    @GetMapping("/api/v1/tasks/assigned-to-me")
    @Operation(summary = "Get tasks assigned to current user (paginated)")
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel(4)
    public ResponseEntity<PaginatedResponse<SubtaskResponse>> getMyTasks(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "dueDate,asc") String sort) {

        User user = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        // Parse sorting
        String[] sortParams = sort.split(",");
        Sort.Direction direction = Sort.Direction.fromString(sortParams[1]);
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortParams[0]));

        Page<Subtask> tasksPage = subtaskRepository.findByAssigneeId(user.getId(), pageable);

        List<SubtaskResponse> content = tasksPage.getContent()
                .stream()
                .map(SubtaskResponse::new)
                .toList();

        return ResponseEntity.ok(new PaginatedResponse<>(tasksPage, content, null));
    }

    @GetMapping("/api/v1/tasks/created-by-me")
    @Operation(summary = "Get tasks created by current user (paginated)")
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<PaginatedResponse<SubtaskResponse>> getTasksICreated(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt,desc") String sort) {

        User user = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        // Parse sorting
        String[] sortParams = sort.split(",");
        Sort.Direction direction = Sort.Direction.fromString(sortParams[1]);
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortParams[0]));

        Page<Subtask> tasksPage = subtaskRepository.findByCreatedById(user.getId(), pageable);

        List<SubtaskResponse> content = tasksPage.getContent()
                .stream()
                .map(SubtaskResponse::new)
                .toList();

        PaginatedResponse<SubtaskResponse> response = new PaginatedResponse<>(tasksPage, content, null);

        return ResponseEntity.ok(response);
    }


    @DeleteMapping("/api/v1/tasks/{taskId}/assignees/{userId}")
    @Operation(summary = "Remove assignee from subtask")
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel(3)
    @Transactional
    public ResponseEntity<Void> removeAssignee(
            @PathVariable Long taskId,
            @PathVariable Long userId) {

        SubtaskAssigneeId id = new SubtaskAssigneeId();
        id.setSubtaskId(taskId);
        id.setUserId(userId);

        if (subtaskAssigneeRepository.existsById(id)) {
            subtaskAssigneeRepository.deleteById(id);

            subtaskReminderRepository.deleteBySubtaskIdAndUserId(taskId, userId);

            cacheService.clearCache("subteamTasks");
            cacheService.clearCache("userTasks");
            cacheService.evictCacheEntry("userProfile", userId.toString());

            return ResponseEntity.ok().build();
        }

        return ResponseEntity.notFound().build();
    }

    @PatchMapping("/api/v1/tasks/{taskId}/dates")
    @Operation(summary = "Update subtask dates (createdAt and/or dueDate)")
    @RequiresAccessLevel(3)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Dates updated successfully"),
            @ApiResponse(responseCode = "404", description = "Subtask not found"),
            @ApiResponse(responseCode = "400", description = "createdAt must be before or at dueDate")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<SubtaskResponse> updateSubtaskDates(
            @PathVariable Long taskId,
            @Valid @RequestBody UpdateSubtaskDatesRequest request) {

        Subtask subtask = subtaskRepository.findById(taskId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subtask not found"));

        // Update createdAt if provided
        if (request.createdAt() != null) {
            subtask.setCreatedAt(request.createdAt());
        }

        // Update dueDate if provided
        if (request.dueDate() != null) {
            subtask.setDueDate(request.dueDate());
        }

        // Validate that createdAt is before or at dueDate
        if (subtask.getCreatedAt() != null && subtask.getDueDate() != null) {
            if (subtask.getCreatedAt().isAfter(subtask.getDueDate())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "createdAt must be before or at dueDate"
                );
            }
        }

        Subtask updated = subtaskRepository.save(subtask);

        // Clear caches
        cacheService.clearCache("subteamTasks");
        cacheService.clearCache("userTasks");

        // Clear user profile caches for all assignees
        List<Long> assigneeIds = subtaskRepository.findAssigneeIdsBySubtaskId(taskId);
        for (Long assigneeId : assigneeIds) {
            cacheService.evictCacheEntry("userProfile", assigneeId.toString());
        }

        return ResponseEntity.ok(new SubtaskResponse(updated));
    }
}