package org.somtech.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.somtech.model.entity.Subtask;
import org.somtech.model.entity.SubtaskAssigneeId;
import org.somtech.model.entity.Subteam;
import org.somtech.model.entity.User;
import org.somtech.model.enumerated.SubtaskStatus;
import org.somtech.model.request.SubtaskRequest;
import org.somtech.model.request.UpdateSubtaskStatusRequest;
import org.somtech.model.response.PaginatedResponse;
import org.somtech.model.response.SubtaskResponse;
import org.somtech.repository.SubtaskAssigneeRepository;
import org.somtech.repository.SubtaskRepository;
import org.somtech.repository.SubteamRepository;
import org.somtech.repository.UserRepository;
import org.somtech.security.RequiresAccessLevel;
import org.somtech.security.SubtaskService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@Tag(name = "Subtask", description = "Subtask management operations")
@RequiresAccessLevel({0, 1, 2})
public class SubtaskController {

    private final SubtaskRepository subtaskRepository;
    private final SubteamRepository subteamRepository;
    private final UserRepository userRepository;
    private final SubtaskAssigneeRepository subtaskAssigneeRepository;
    private final SubtaskService subtaskService;

    @Autowired
    public SubtaskController(SubtaskRepository subtaskRepository,
                             SubteamRepository subteamRepository,
                             UserRepository userRepository,
                             SubtaskAssigneeRepository subtaskAssigneeRepository,
                             SubtaskService subtaskService) {
        this.subtaskRepository = subtaskRepository;
        this.subteamRepository = subteamRepository;
        this.userRepository = userRepository;
        this.subtaskAssigneeRepository = subtaskAssigneeRepository;
        this.subtaskService = subtaskService;
    }

    @PostMapping("/api/subteams/{subteamId}/tasks")
    @Operation(summary = "Create a new subtask")
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Subtask created successfully",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = """
                                    {
                                        "id": 1,
                                        "status": "TODO",
                                        "title": "Implement auth system",
                                        "assignee": null
                                    }"""
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Subteam not found",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Subteam not found\", \"message\": null}"
                            )
                    )
            )
    })
    @RequiresAccessLevel(3)
    @Caching(evict = {
            @CacheEvict(value = "subteamTasks", key = "{#subteamId, 'all'}"),
            @CacheEvict(value = "subteamTasks", key = "{#subteamId, null, null, 0, 10}"),
            @CacheEvict(value = "userTasks", allEntries = true)
    })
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
        subtask.setCreatedAt(LocalDateTime.now());

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new SubtaskResponse(subtaskRepository.save(subtask)));
    }

    @GetMapping("/api/subteams/{subteamId}/tasks")
    @Operation(
            summary = "List all tasks in subteam",
            description = "Retrieve paginated list of all tasks in a specific subteam",
            tags = {"Subtask"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Tasks retrieved successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = PaginatedResponse.class),
                            examples = @ExampleObject(
                                    value = """
                {
                    "content": [
                        {
                            "taskId": 55,
                            "title": "Implement Auth System",
                            "status": "IN_PROGRESS",
                            "dueDate": "2024-03-15T00:00:00",
                            "subteamName": "Software Team",
                            "assignedBy": "jane.smith"
                        }
                    ],
                    "currentPage": 0,
                    "pageSize": 10,
                    "totalItems": 35,
                    "totalPages": 4,
                    "sort": {
                        "orders": ["createdAt,desc"]
                    }
                }"""
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Subteam not found",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Not Found\", \"message\": \"Subteam not found\"}"
                            )
                    )
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel(4)
    @Cacheable(value = "subteamTasks", key = "{#subteamId, 'all'}")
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

    @Operation(
            summary = "Assign subtask to user",
            description = "Assign a user as the head/assignee of a subtask"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Subtask assigned successfully",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = """
                                    {
                                        "id": 1,
                                        "status": "TODO",
                                        "title": "Implement auth system",
                                        "assignee": "john.doe"
                                    }"""
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Subtask or user not found"
            )
    })

    @PutMapping("/api/tasks/{taskId}/assign")
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel(3)
    public ResponseEntity<SubtaskResponse> assignUsers(
            @PathVariable Long taskId,
            @RequestBody List<Long> userIds,
            @AuthenticationPrincipal UserDetails userDetails) {

        Subtask subtask = subtaskService.assignUsers(taskId, userIds, userDetails.getUsername());
        return ResponseEntity.ok(new SubtaskResponse(subtask));
    }

    @PatchMapping("/api/tasks/{taskId}/status")
    @Operation(summary = "Update subtask status")
    @RequiresAccessLevel(3)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Status updated successfully"),
            @ApiResponse(responseCode = "404", description = "Subtask not found")
    })
    @CacheEvict(value = {"subteamTasks", "userTasks"}, allEntries = true)
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<SubtaskResponse> updateStatus(
            @PathVariable Long taskId,
            @Valid @RequestBody UpdateSubtaskStatusRequest request) {

        Subtask subtask = subtaskRepository.findById(taskId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subtask not found"));

        subtask.setStatus(request.status());
        return ResponseEntity.ok(new SubtaskResponse(subtaskRepository.save(subtask)));
    }

    @DeleteMapping("/api/tasks/{taskId}")
    @Operation(summary = "Delete subtask")
    @RequiresAccessLevel(3)
    @CacheEvict(value = {"subteamTasks", "userTasks"}, allEntries = true)
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<Void> deleteSubtask(@PathVariable Long taskId) {
        if (!subtaskRepository.existsById(taskId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Subtask not found");
        }
        subtaskRepository.deleteById(taskId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/tasks/{taskId}")
    @Operation(summary = "Get subtask details")
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel(4)
    public ResponseEntity<SubtaskResponse> getSubtask(@PathVariable Long taskId) {
        Subtask subtask = subtaskRepository.findById(taskId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subtask not found"));
        return ResponseEntity.ok(new SubtaskResponse(subtask));
    }
    @GetMapping("/api/tasks/assigned-to-me")
    @Operation(summary = "Get tasks assigned to current user (paginated)")
    @SecurityRequirement(name = "Bearer Authentication")
    @Cacheable(value = "userTasks", key = "{#userDetails.username, 'assigned'}")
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

        // Changed from findByAssignedToId to findByAssigneeId
        Page<Subtask> tasksPage = subtaskRepository.findByAssigneeId(user.getId(), pageable);

        List<SubtaskResponse> content = tasksPage.getContent()
                .stream()
                .map(SubtaskResponse::new)
                .toList();

        return ResponseEntity.ok(new PaginatedResponse<>(tasksPage, content, null));
    }
    @GetMapping("/api/tasks/created-by-me")
    @Operation(summary = "Get tasks created by current user (paginated)")
    @Cacheable(value = "userTasks", key = "{#userDetails.username, 'created'}")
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

        return ResponseEntity.ok(new PaginatedResponse<>(tasksPage, content, null));
    }

    @DeleteMapping("/api/tasks/{taskId}/assignees/{userId}")
    @Operation(summary = "Remove assignee from subtask")
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel(3)
    public ResponseEntity<Void> removeAssignee(
            @PathVariable Long taskId,
            @PathVariable Long userId) {

        SubtaskAssigneeId id = new SubtaskAssigneeId();
        id.setSubtaskId(taskId);
        id.setUserId(userId);

        if (subtaskAssigneeRepository.existsById(id)) {
            subtaskAssigneeRepository.deleteById(id);
            return ResponseEntity.ok().build();
        }

        return ResponseEntity.notFound().build();
    }
}