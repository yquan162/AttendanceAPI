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
import org.somtech.model.entity.*;
import org.somtech.model.enumerated.SubtaskStatus;
import org.somtech.model.request.CreateSubteamRequest;
import org.somtech.model.response.PaginatedResponse;
import org.somtech.model.response.SubtaskResponse;
import org.somtech.model.response.SubteamResponse;
import org.somtech.repository.*;
import org.somtech.security.RequiresAccessLevel;
import org.somtech.security.SubteamService;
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
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/subteams")
@Tag(name = "Subteam", description = "Subteam management operations")
@RequiresAccessLevel({0, 1, 2})
public class SubteamController {

    private final SubteamRepository subteamRepository;
    private final UserRepository userRepository;
    private final SubteamService subteamService;
    private SubtaskRepository subtaskRepository;
    private final SubteamMemberRepository subteamMemberRepository;
    private final SubteamCoLeadRepository subteamCoLeadRepository;

    @Autowired
    public SubteamController(SubteamRepository subteamRepository,
                             UserRepository userRepository,
                             SubteamService subteamService,
                             SubteamMemberRepository subteamMemberRepository,
                             SubteamCoLeadRepository subteamCoLeadRepository,
                             SubtaskRepository subtaskRepository) {
        this.subteamRepository = subteamRepository;
        this.userRepository = userRepository;
        this.subteamService = subteamService;
        this.subteamMemberRepository = subteamMemberRepository;
        this.subteamCoLeadRepository = subteamCoLeadRepository;
        this.subtaskRepository = subtaskRepository;
    }

    @PostMapping
    @Operation(summary = "Create a new subteam")
    @SecurityRequirement(name = "Bearer Authentication")
    @CacheEvict(value = "subteamList", allEntries = true)
    public ResponseEntity<SubteamResponse> createSubteam(@Valid @RequestBody CreateSubteamRequest request) {
        Subteam subteam = subteamService.createSubteam(request.name(), request.description());
        List<SubteamResponse.UserInfo> emptyCoLeads = Collections.emptyList();
        Page<SubteamResponse.UserInfo> emptyMembers = Page.empty();

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new SubteamResponse(subteam, emptyCoLeads, emptyMembers));
    }

    @GetMapping
    @Operation(summary = "List all subteams (paginated)")
    @SecurityRequirement(name = "Bearer Authentication")
    @Cacheable(value = "subteamList", key = "{#page, #size}")
    @RequiresAccessLevel(4)
    public ResponseEntity<PaginatedResponse<SubteamResponse>> getAllSubteams(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Pageable pageable = PageRequest.of(page, size);
        Page<Subteam> subteamsPage = subteamRepository.findAll(pageable);

        List<SubteamResponse> content = subteamsPage.getContent()
                .stream()
                .map(subteam -> {
                    // Get co-leads for each subteam
                    List<SubteamResponse.UserInfo> coLeads = subteamCoLeadRepository
                            .findCoLeadsBySubteamId(subteam.getId())
                            .stream()
                            .map(c -> new SubteamResponse.UserInfo(
                                    c.getUser().getId(),
                                    c.getUser().getUsername(),
                                    c.getUser().getRealName(),
                                    c.getUser().getEmail()))
                            .toList();

                    // Get members for each subteam
                    Page<SubteamResponse.UserInfo> members = subteamMemberRepository
                            .findBySubteamId(subteam.getId(), PageRequest.of(0, 10))
                            .map(m -> new SubteamResponse.UserInfo(
                                    m.getUser().getId(),
                                    m.getUser().getUsername(),
                                    m.getUser().getRealName(),
                                    m.getUser().getEmail()));

                    return new SubteamResponse(subteam, coLeads, members);
                })
                .toList();

        return ResponseEntity.ok(new PaginatedResponse<>(subteamsPage, content, null));
    }


    @GetMapping("/{id}")
    @SecurityRequirement(name = "Bearer Authentication")
    @Operation(summary = "Get subteam details")
    @Cacheable(value = "subteamDetails", key = "#id")
    @RequiresAccessLevel(4)
    public ResponseEntity<SubteamResponse> getSubteamById(@PathVariable Long id) {
        // Use a simple findById instead of findByIdWithCoLeads
        Subteam subteam = subteamRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        // Get co-leads using a separate query (like in getAllSubteams)
        List<SubteamResponse.UserInfo> coLeads = subteamCoLeadRepository
                .findCoLeadsBySubteamId(id)
                .stream()
                .map(c -> new SubteamResponse.UserInfo(
                        c.getUser().getId(),
                        c.getUser().getUsername(),
                        c.getUser().getRealName(),
                        c.getUser().getEmail()))
                .collect(Collectors.toList());

        // Get members using a separate query
        Page<SubteamResponse.UserInfo> members = subteamMemberRepository
                .findBySubteamId(id, PageRequest.of(0, 10))
                .map(m -> new SubteamResponse.UserInfo(
                        m.getUser().getId(),
                        m.getUser().getUsername(),
                        m.getUser().getRealName(),
                        m.getUser().getEmail()));

        return ResponseEntity.ok(new SubteamResponse(subteam, coLeads, members));
    }

    @PutMapping("/{subteamId}/lead/{userId}")
    @SecurityRequirement(name = "Bearer Authentication")
    @Operation(summary = "Assign subteam lead")
    @Caching(evict = {
            @CacheEvict(value = "subteamDetails", key = "#subteamId"),
            @CacheEvict(value = "subteamList", allEntries = true)
    })
    public ResponseEntity<SubteamResponse> assignLead(
            @PathVariable Long subteamId,
            @PathVariable Long userId) {
        subteamService.assignLead(subteamId, userId);

        Subteam subteam = subteamRepository.findById(subteamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        // Get co-leads
        List<SubteamResponse.UserInfo> coLeads = subteamCoLeadRepository
                .findCoLeadsBySubteamId(subteamId)
                .stream()
                .map(c -> new SubteamResponse.UserInfo(
                        c.getUser().getId(),
                        c.getUser().getUsername(),
                        c.getUser().getRealName(),
                        c.getUser().getEmail()))
                .toList();

        // Get members
        Page<SubteamResponse.UserInfo> members = subteamMemberRepository
                .findBySubteamId(subteamId, PageRequest.of(0, 10))
                .map(m -> new SubteamResponse.UserInfo(
                        m.getUser().getId(),
                        m.getUser().getUsername(),
                        m.getUser().getRealName(),
                        m.getUser().getEmail()));

        return ResponseEntity.ok(new SubteamResponse(subteam, coLeads, members));
    }
    @GetMapping("/{subteamId}/tasks/filtered")  // Changed from /tasks to /tasks/filtered
    @Operation(
            summary = "List subteam tasks with filtering (paginated)",
            description = "Retrieve filtered and paginated list of tasks for a specific subteam",
            tags = {"Subteam"}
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
                        "orders": ["dueDate,asc"]
                    },
                    "metadata": {
                        "statusFilter": "IN_PROGRESS",
                        "assigneeFilter": 123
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
    @Cacheable(value = "subteamTasks", key = "{#subteamId, #status, #priority, #page, #size}")
    @RequiresAccessLevel(4)
    public ResponseEntity<PaginatedResponse<SubtaskResponse>> getSubteamTasks(
            @Parameter(description = "Subteam ID", example = "1")
            @PathVariable Long subteamId,

            @Parameter(description = "Filter by status", example = "IN_PROGRESS")
            @RequestParam(required = false) SubtaskStatus status,

            @Parameter(description = "Filter by assignee ID", example = "123")
            @RequestParam(required = false) Long assigneeId,

            @Parameter(description = "Page number (0-based)", example = "0")
            @RequestParam(defaultValue = "0") int page,

            @Parameter(description = "Items per page", example = "10")
            @RequestParam(defaultValue = "10") int size,

            @Parameter(description = "Sort field,direction", example = "dueDate,asc")
            @RequestParam(defaultValue = "dueDate,asc") String sort) {

        if(assigneeId != null && !userRepository.existsById(assigneeId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Cannot filter by nonexistent user");
        }
        if(!subteamRepository.existsById(subteamId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Cannot filter by nonexistent subteam");
        }
        String[] sortParams = sort.split(",");
        Sort.Direction direction = Sort.Direction.fromString(sortParams[1]);
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortParams[0]));

        Page<Subtask> tasksPage = subtaskRepository.findBySubteamIdAndFilters(
                subteamId, status, assigneeId, pageable);

        List<SubtaskResponse> content = tasksPage.getContent()
                .stream()
                .map(SubtaskResponse::new)
                .toList();

        // Add metadata about current filters
        Map<String, Object> metadata = new HashMap<>();
        if (status != null) metadata.put("statusFilter", status);
        if (assigneeId != null) metadata.put("assigneeFilter", assigneeId);

        return ResponseEntity.ok(new PaginatedResponse<>(tasksPage, content, metadata));
    }
    @PutMapping("/{subteamId}/co-lead/{userId}")
    @Operation(summary = "Assign subteam co-lead")
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<SubteamResponse> addCoLead(
            @PathVariable Long subteamId,
            @PathVariable Long userId) {
        subteamService.addCoLead(subteamId, userId);

        Subteam subteam = subteamRepository.findById(subteamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        // Get updated co-leads
        List<SubteamResponse.UserInfo> coLeads = subteamCoLeadRepository
                .findCoLeadsBySubteamId(subteamId)
                .stream()
                .map(c -> new SubteamResponse.UserInfo(
                        c.getUser().getId(),
                        c.getUser().getUsername(),
                        c.getUser().getRealName(),
                        c.getUser().getEmail()))
                .toList();

        // Get members
        Page<SubteamResponse.UserInfo> members = subteamMemberRepository
                .findBySubteamId(subteamId, PageRequest.of(0, 10))
                .map(m -> new SubteamResponse.UserInfo(
                        m.getUser().getId(),
                        m.getUser().getUsername(),
                        m.getUser().getRealName(),
                        m.getUser().getEmail()));

        return ResponseEntity.ok(new SubteamResponse(subteam, coLeads, members));
    }

    @PutMapping("/{subteamId}/member/{userId}")
    @Operation(summary = "Add member to subteam")
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<SubteamResponse> addMember(
            @PathVariable Long subteamId,
            @PathVariable Long userId) {
        subteamService.addMember(subteamId, userId);

        Subteam subteam = subteamRepository.findById(subteamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        // Get co-leads
        List<SubteamResponse.UserInfo> coLeads = subteamCoLeadRepository
                .findCoLeadsBySubteamId(subteamId)
                .stream()
                .map(c -> new SubteamResponse.UserInfo(
                        c.getUser().getId(),
                        c.getUser().getUsername(),
                        c.getUser().getRealName(),
                        c.getUser().getEmail()))
                .toList();

        // Get updated members
        Page<SubteamResponse.UserInfo> members = subteamMemberRepository
                .findBySubteamId(subteamId, PageRequest.of(0, 10))
                .map(m -> new SubteamResponse.UserInfo(
                        m.getUser().getId(),
                        m.getUser().getUsername(),
                        m.getUser().getRealName(),
                        m.getUser().getEmail()));

        return ResponseEntity.ok(new SubteamResponse(subteam, coLeads, members));
    }

    @DeleteMapping("/{subteamId}/lead")
    @Operation(summary = "Remove subteam lead")
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel({0, 1})
    @Caching(evict = {
            @CacheEvict(value = "subteamDetails", key = "#subteamId"),
            @CacheEvict(value = "subteamList", allEntries = true)
    })
    public ResponseEntity<SubteamResponse> removeLead(@PathVariable Long subteamId) {
        subteamService.removeLead(subteamId);

        Subteam subteam = subteamRepository.findById(subteamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        // Get co-leads
        List<SubteamResponse.UserInfo> coLeads = subteamCoLeadRepository
                .findCoLeadsBySubteamId(subteamId)
                .stream()
                .map(c -> new SubteamResponse.UserInfo(
                        c.getUser().getId(),
                        c.getUser().getUsername(),
                        c.getUser().getRealName(),
                        c.getUser().getEmail()))
                .toList();

        // Get members
        Page<SubteamResponse.UserInfo> members = subteamMemberRepository
                .findBySubteamId(subteamId, PageRequest.of(0, 10))
                .map(m -> new SubteamResponse.UserInfo(
                        m.getUser().getId(),
                        m.getUser().getUsername(),
                        m.getUser().getRealName(),
                        m.getUser().getEmail()));

        return ResponseEntity.ok(new SubteamResponse(subteam, coLeads, members));
    }

    @DeleteMapping("/{subteamId}/co-lead/{userId}")
    @Operation(summary = "Remove co-lead from subteam")
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel({0, 1})
    public ResponseEntity<SubteamResponse> removeCoLead(
            @PathVariable Long subteamId,
            @PathVariable Long userId) {
        subteamService.removeCoLead(subteamId, userId);

        Subteam subteam = subteamRepository.findById(subteamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        // Get updated co-leads
        List<SubteamResponse.UserInfo> coLeads = subteamCoLeadRepository
                .findCoLeadsBySubteamId(subteamId)
                .stream()
                .map(c -> new SubteamResponse.UserInfo(
                        c.getUser().getId(),
                        c.getUser().getUsername(),
                        c.getUser().getRealName(),
                        c.getUser().getEmail()))
                .toList();

        // Get members
        Page<SubteamResponse.UserInfo> members = subteamMemberRepository
                .findBySubteamId(subteamId, PageRequest.of(0, 10))
                .map(m -> new SubteamResponse.UserInfo(
                        m.getUser().getId(),
                        m.getUser().getUsername(),
                        m.getUser().getRealName(),
                        m.getUser().getEmail()));

        return ResponseEntity.ok(new SubteamResponse(subteam, coLeads, members));
    }

    @DeleteMapping("/{subteamId}/member/{userId}")
    @Operation(summary = "Remove member from subteam")
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel(3)
    public ResponseEntity<SubteamResponse> removeMember(
            @PathVariable Long subteamId,
            @PathVariable Long userId) {
        subteamService.removeMember(subteamId, userId);

        Subteam subteam = subteamRepository.findById(subteamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        // Get co-leads
        List<SubteamResponse.UserInfo> coLeads = subteamCoLeadRepository
                .findCoLeadsBySubteamId(subteamId)
                .stream()
                .map(c -> new SubteamResponse.UserInfo(
                        c.getUser().getId(),
                        c.getUser().getUsername(),
                        c.getUser().getRealName(),
                        c.getUser().getEmail()))
                .toList();

        // Get updated members
        Page<SubteamResponse.UserInfo> members = subteamMemberRepository
                .findBySubteamId(subteamId, PageRequest.of(0, 10))
                .map(m -> new SubteamResponse.UserInfo(
                        m.getUser().getId(),
                        m.getUser().getUsername(),
                        m.getUser().getRealName(),
                        m.getUser().getEmail()));

        return ResponseEntity.ok(new SubteamResponse(subteam, coLeads, members));
    }

}