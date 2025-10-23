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
import org.somtech.service.SubteamService;
import org.somtech.service.CacheService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/subteams")
@Tag(name = "Subteam", description = "Subteam management operations")
@RequiresAccessLevel({0, 1, 2})
public class SubteamController {

    private final SubteamRepository subteamRepository;
    private final UserRepository userRepository;
    private final SubteamService subteamService;
    private final SubtaskRepository subtaskRepository;
    private final SubteamMemberRepository subteamMemberRepository;
    private final SubteamCoLeadRepository subteamCoLeadRepository;
    private final CacheService cacheService;

    @Autowired
    public SubteamController(SubteamRepository subteamRepository,
                             UserRepository userRepository,
                             SubteamService subteamService,
                             SubteamMemberRepository subteamMemberRepository,
                             SubteamCoLeadRepository subteamCoLeadRepository,
                             SubtaskRepository subtaskRepository,
                             CacheService cacheService) {
        this.subteamRepository = subteamRepository;
        this.userRepository = userRepository;
        this.subteamService = subteamService;
        this.subteamMemberRepository = subteamMemberRepository;
        this.subteamCoLeadRepository = subteamCoLeadRepository;
        this.subtaskRepository = subtaskRepository;
        this.cacheService = cacheService;
    }

    @PostMapping
    @Operation(summary = "Create a new subteam")
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<SubteamResponse> createSubteam(@Valid @RequestBody CreateSubteamRequest request) {
        // UPDATED: Now requires teamId parameter
        Subteam subteam = subteamService.createSubteam(request.name(), request.description(), request.teamId());

        List<SubteamResponse.UserInfo> emptyCoLeads = Collections.emptyList();

        // Create an empty list for the content
        List<SubteamResponse.UserInfo> emptyMemberList = Collections.emptyList();
        // Create a default Pageable (e.g., page 0, size 10 or even 0)
        Pageable defaultPageable = PageRequest.of(0, 10); // Or PageRequest.of(0, 0)
        // Create a PageImpl with empty content, the default pageable, and 0 total elements
        Page<SubteamResponse.UserInfo> emptyMembersPage = new PageImpl<>(emptyMemberList, defaultPageable, 0);

        cacheService.clearCache("subteamList");

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new SubteamResponse(subteam, emptyCoLeads, emptyMembersPage));
    }

    @GetMapping
    @Operation(summary = "List all subteams (paginated)")
    @SecurityRequirement(name = "Bearer Authentication")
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

        PaginatedResponse<SubteamResponse> response = new PaginatedResponse<>(subteamsPage, content, null);

        return ResponseEntity.ok(response);
    }


    @GetMapping("/{id}")
    @SecurityRequirement(name = "Bearer Authentication")
    @Operation(summary = "Get subteam details")
    @RequiresAccessLevel(4)
    public ResponseEntity<SubteamResponse> getSubteamById(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page, // Added page parameter
            @RequestParam(defaultValue = "10") int size // Added size parameter
            ) {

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

                // Get PAGINATED members using a separate query
                Pageable memberPageable = PageRequest.of(page, size); // Use parameters
                Page<SubteamResponse.UserInfo> membersPage = subteamMemberRepository
                    .findBySubteamId(id, memberPageable)
                    .map(m -> new SubteamResponse.UserInfo(
                            m.getUser().getId(),
                            m.getUser().getUsername(),
                            m.getUser().getRealName(),
                            m.getUser().getEmail()));
        // Construct the response, passing the Page object for members
        SubteamResponse response = new SubteamResponse(subteam, coLeads, membersPage);

        return ResponseEntity.ok(response);
    }

    @PutMapping("/{subteamId}/lead/{userId}")
    @SecurityRequirement(name = "Bearer Authentication")
    @Operation(summary = "Assign subteam lead")
    public ResponseEntity<SubteamResponse> assignLead(
            @PathVariable Long subteamId,
            @PathVariable Long userId) {
        subteamService.assignLead(subteamId, userId);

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

        // Clear caches - UPDATED
        cacheService.clearCache("subteamList");
        cacheService.evictCacheEntry("userProfile", userId.toString());

        return ResponseEntity.ok(new SubteamResponse(subteam, coLeads, members));
    }

    @GetMapping("/{subteamId}/tasks/filtered")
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

        PaginatedResponse<SubtaskResponse> response = new PaginatedResponse<>(tasksPage, content, metadata);

        return ResponseEntity.ok(response);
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

        // Clear relevant caches - UPDATED
        cacheService.clearCache("subteamList");
        cacheService.evictCacheEntry("userProfile", userId.toString());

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

        // Clear relevant caches - UPDATED
        cacheService.clearCache("subteamList");
        cacheService.evictCacheEntry("userProfile", userId.toString());

        return ResponseEntity.ok(new SubteamResponse(subteam, coLeads, members));
    }

    @DeleteMapping("/{subteamId}/lead")
    @Operation(summary = "Remove subteam lead")
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel({0, 1})
    public ResponseEntity<SubteamResponse> removeLead(@PathVariable Long subteamId) {
        Subteam subteam = subteamRepository.findById(subteamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        Long oldLeadId = null;

        // Store old lead ID for cache invalidation
        if (subteam.getLead() != null) {
            oldLeadId = subteam.getLead().getId();
        }

        subteamService.removeLead(subteamId);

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

        // Clear relevant caches - UPDATED
        cacheService.clearCache("subteamList");

        // Clear old lead's profile cache if existed
        if (oldLeadId != null) {
            cacheService.evictCacheEntry("userProfile", oldLeadId.toString());
        }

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

        // Clear relevant caches - UPDATED
        cacheService.clearCache("subteamList");
        cacheService.evictCacheEntry("userProfile", userId.toString());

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

        // Clear relevant caches - UPDATED
        cacheService.clearCache("subteamList");
        cacheService.evictCacheEntry("userProfile", userId.toString());

        return ResponseEntity.ok(new SubteamResponse(subteam, coLeads, members));
    }
    @PutMapping("/{subteamId}/team/{teamId}")
    @Operation(
            summary = "Reassign subteam to a different team",
            description = "Move a subteam to a different parent team (propagates all members to new team/project)",
            tags = {"Subteam"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Subteam reassigned successfully"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Subteam or team not found",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Not Found\", \"message\": \"Subteam not found\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Subteam name already exists in target team",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Conflict\", \"message\": \"A subteam with the name 'Frontend' already exists in the target team\"}"
                            )
                    )
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel({0, 1})
    public ResponseEntity<Void> reassignToTeam(
            @Parameter(description = "Subteam ID", example = "1")
            @PathVariable Long subteamId,
            @Parameter(description = "New team ID", example = "2")
            @PathVariable Long teamId) {

        subteamService.reassignToTeam(subteamId, teamId);
        return ResponseEntity.ok().build();
    }
    @DeleteMapping("/{id}")
    @Operation(
            summary = "Delete subteam",
            description = "Delete a subteam (cascade deletes all subtasks, co-leads, and members)",
            tags = {"Subteam"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Subteam deleted successfully"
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
    @RequiresAccessLevel({0, 1})
    public ResponseEntity<Void> deleteSubteam(
            @Parameter(description = "Subteam ID", example = "1")
            @PathVariable Long id) {

        subteamService.deleteSubteam(id);
        cacheService.clearCache("subteamList");
        return ResponseEntity.noContent().build();
    }
}