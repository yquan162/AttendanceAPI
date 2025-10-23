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
import org.somtech.model.request.CreateProjectRequest;
import org.somtech.model.request.UpdateProjectRequest;
import org.somtech.model.response.*;
import org.somtech.repository.*;
import org.somtech.security.RequiresAccessLevel;
import org.somtech.service.ProjectService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/projects")
@Tag(name = "Project", description = "Project management operations")
@RequiresAccessLevel({0, 1, 2})
@SecurityRequirement(name = "Bearer Authentication")
public class ProjectController {
    
    private final ProjectService projectService;
    private final ProjectRepository projectRepository;
    private final ProjectManagerRepository projectManagerRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final TeamRepository teamRepository;

    @Autowired
    public ProjectController(
            ProjectService projectService,
            ProjectRepository projectRepository,
            ProjectManagerRepository projectManagerRepository,
            ProjectMemberRepository projectMemberRepository,
            TeamRepository teamRepository) {
        this.projectService = projectService;
        this.projectRepository = projectRepository;
        this.projectManagerRepository = projectManagerRepository;
        this.projectMemberRepository = projectMemberRepository;
        this.teamRepository = teamRepository;
    }

    // ==================== PROJECT CRUD ====================

    @PostMapping
    @Operation(
            summary = "Create a new project",
            description = "Creates a new project with the provided name and description",
            tags = {"Project"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Project created successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ProjectResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Project name already exists",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Conflict\", \"message\": \"A project with the name 'Project Alpha' already exists\"}"
                            )
                    )
            )
    })
    @RequiresAccessLevel({0, 1})
    public ResponseEntity<ProjectResponse> createProject(@Valid @RequestBody CreateProjectRequest request) {
        Project project = projectService.createProject(request.name(), request.description());
        
        List<ProjectResponse.UserInfo> managers = Collections.emptyList();
        
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ProjectResponse(project, managers));
    }

    @GetMapping
    @Operation(
            summary = "List all projects",
            description = "Retrieve a paginated list of all projects",
            tags = {"Project"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Projects retrieved successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = Page.class)
                    )
            )
    })
    @RequiresAccessLevel({0, 1, 2})
    public ResponseEntity<Page<ProjectResponse>> getAllProjects(
            @Parameter(description = "Page number (0-based)", example = "0")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Items per page", example = "10")
            @RequestParam(defaultValue = "10") int size) {
        
        Pageable pageable = PageRequest.of(page, size);
        Page<Project> projects = projectRepository.findAll(pageable);
        
        Page<ProjectResponse> response = projects.map(project -> {
            List<ProjectResponse.UserInfo> managers = projectManagerRepository
                    .findManagersByProjectId(project.getId())
                    .stream()
                    .map(pm -> new ProjectResponse.UserInfo(
                            pm.getUser().getId(),
                            pm.getUser().getUsername(),
                            pm.getUser().getRealName(),
                            pm.getUser().getEmail()))
                    .collect(Collectors.toList());
            
            return new ProjectResponse(project, managers);
        });
        
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}")
    @Operation(
            summary = "Get project by ID",
            description = "Retrieve a specific project by its ID",
            tags = {"Project"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Project found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ProjectResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Project not found",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Not Found\", \"message\": \"Project not found\"}"
                            )
                    )
            )
    })
    @RequiresAccessLevel({0, 1, 2})
    public ResponseEntity<ProjectResponse> getProjectById(
            @Parameter(description = "Project ID", example = "1")
            @PathVariable Long id) {
        Project project = projectService.getProjectById(id);
        
        List<ProjectResponse.UserInfo> managers = projectManagerRepository
                .findManagersByProjectId(id)
                .stream()
                .map(pm -> new ProjectResponse.UserInfo(
                        pm.getUser().getId(),
                        pm.getUser().getUsername(),
                        pm.getUser().getRealName(),
                        pm.getUser().getEmail()))
                .collect(Collectors.toList());
        
        return ResponseEntity.ok(new ProjectResponse(project, managers));
    }

    @GetMapping("/{id}/details")
    @Operation(
            summary = "Get project details with teams",
            description = "Retrieve detailed project information including all teams",
            tags = {"Project"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Project details retrieved successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ProjectDetailResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Project not found",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Not Found\", \"message\": \"Project not found\"}"
                            )
                    )
            )
    })
    @RequiresAccessLevel({0, 1, 2})
    public ResponseEntity<ProjectDetailResponse> getProjectDetails(
            @Parameter(description = "Project ID", example = "1")
            @PathVariable Long id,
            @Parameter(description = "Page number (0-based)", example = "0")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Items per page", example = "10")
            @RequestParam(defaultValue = "10") int size) {
        
        Project project = projectService.getProjectById(id);
        
        List<ProjectResponse.UserInfo> managers = projectManagerRepository
                .findManagersByProjectId(id)
                .stream()
                .map(pm -> new ProjectResponse.UserInfo(
                        pm.getUser().getId(),
                        pm.getUser().getUsername(),
                        pm.getUser().getRealName(),
                        pm.getUser().getEmail()))
                .collect(Collectors.toList());
        
        ProjectResponse projectResponse = new ProjectResponse(project, managers);
        
        Pageable pageable = PageRequest.of(page, size);
        Page<Team> teams = teamRepository.findByProjectId(id, pageable);
        
        Page<TeamResponse> teamsResponse = teams.map(team -> {
            List<TeamResponse.UserInfo> coLeads = Collections.emptyList();
            List<TeamResponse.UserInfo> emptyMembers = Collections.emptyList();
            Page<TeamResponse.UserInfo> members = new org.springframework.data.domain.PageImpl<>(
                    emptyMembers, PageRequest.of(0, 10), 0);
            return new TeamResponse(team, coLeads, members);
        });
        
        return ResponseEntity.ok(new ProjectDetailResponse(projectResponse, teamsResponse));
    }

    @PutMapping("/{id}")
    @Operation(
            summary = "Update project",
            description = "Update project name and/or description",
            tags = {"Project"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Project updated successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ProjectResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Project not found",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Not Found\", \"message\": \"Project not found\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Project name already exists",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Conflict\", \"message\": \"A project with the name 'New Name' already exists\"}"
                            )
                    )
            )
    })
    @RequiresAccessLevel({0, 1})
    public ResponseEntity<ProjectResponse> updateProject(
            @Parameter(description = "Project ID", example = "1")
            @PathVariable Long id,
            @Valid @RequestBody UpdateProjectRequest request) {
        
        Project project = projectService.updateProject(id, request.name(), request.description());
        
        List<ProjectResponse.UserInfo> managers = projectManagerRepository
                .findManagersByProjectId(id)
                .stream()
                .map(pm -> new ProjectResponse.UserInfo(
                        pm.getUser().getId(),
                        pm.getUser().getUsername(),
                        pm.getUser().getRealName(),
                        pm.getUser().getEmail()))
                .collect(Collectors.toList());
        
        return ResponseEntity.ok(new ProjectResponse(project, managers));
    }

    @DeleteMapping("/{id}")
    @Operation(
            summary = "Delete project",
            description = "Delete a project (only if it has no teams)",
            tags = {"Project"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Project deleted successfully"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Project not found",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Not Found\", \"message\": \"Project not found\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Project has teams",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Conflict\", \"message\": \"Cannot delete project with existing teams. Remove or reassign teams first.\"}"
                            )
                    )
            )
    })
    @RequiresAccessLevel({0, 1})
    public ResponseEntity<Void> deleteProject(
            @Parameter(description = "Project ID", example = "1")
            @PathVariable Long id) {
        projectService.deleteProject(id);
        return ResponseEntity.noContent().build();
    }

    // ==================== MANAGER MANAGEMENT ====================

    @PostMapping("/{projectId}/managers/{userId}")
    @Operation(
            summary = "Add project manager",
            description = "Add a manager to the project (maximum 2 managers per project)",
            tags = {"Project"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Manager added successfully"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Project or user not found",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Not Found\", \"message\": \"User not found\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "User is already a manager or project has 2 managers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Conflict\", \"message\": \"Project already has 2 managers. Remove a manager before adding a new one.\"}"
                            )
                    )
            )
    })
    @RequiresAccessLevel({0, 1})
    public ResponseEntity<Void> addManager(
            @Parameter(description = "Project ID", example = "1")
            @PathVariable Long projectId,
            @Parameter(description = "User ID", example = "5")
            @PathVariable Long userId) {
        
        projectService.addManager(projectId, userId);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @DeleteMapping("/{projectId}/managers/{userId}")
    @Operation(
            summary = "Remove project manager",
            description = "Remove a manager from the project (must have at least 1 manager)",
            tags = {"Project"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Manager removed successfully"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "User is not a manager of this project",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Not Found\", \"message\": \"User is not a manager of this project\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Cannot remove the last manager",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Conflict\", \"message\": \"Cannot remove the last manager. Projects must have at least 1 manager.\"}"
                            )
                    )
            )
    })
    @RequiresAccessLevel({0, 1})
    public ResponseEntity<Void> removeManager(
            @Parameter(description = "Project ID", example = "1")
            @PathVariable Long projectId,
            @Parameter(description = "User ID", example = "5")
            @PathVariable Long userId) {
        
        projectService.removeManager(projectId, userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{projectId}/managers")
    @Operation(
            summary = "List project managers",
            description = "Get all managers of a project",
            tags = {"Project"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Managers retrieved successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ProjectResponse.UserInfo.class)
                    )
            )
    })
    @RequiresAccessLevel({0, 1, 2})
    public ResponseEntity<List<ProjectResponse.UserInfo>> getManagers(
            @Parameter(description = "Project ID", example = "1")
            @PathVariable Long projectId) {
        List<ProjectResponse.UserInfo> managers = projectManagerRepository
                .findManagersByProjectId(projectId)
                .stream()
                .map(pm -> new ProjectResponse.UserInfo(
                        pm.getUser().getId(),
                        pm.getUser().getUsername(),
                        pm.getUser().getRealName(),
                        pm.getUser().getEmail()))
                .collect(Collectors.toList());
        
        return ResponseEntity.ok(managers);
    }

    // ==================== MEMBER MANAGEMENT ====================

    @PostMapping("/{projectId}/members/{userId}")
    @Operation(
            summary = "Add project member",
            description = "Add a member directly to the project",
            tags = {"Project"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Member added successfully"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Project or user not found",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Not Found\", \"message\": \"User not found\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "User is already a member of this project",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Conflict\", \"message\": \"User is already a member of this project\"}"
                            )
                    )
            )
    })
    @RequiresAccessLevel({0, 1})
    public ResponseEntity<Void> addMember(
            @Parameter(description = "Project ID", example = "1")
            @PathVariable Long projectId,
            @Parameter(description = "User ID", example = "10")
            @PathVariable Long userId) {
        
        projectService.addMemberDirect(projectId, userId);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @DeleteMapping("/{projectId}/members/{userId}")
    @Operation(
            summary = "Remove project member",
            description = "Remove a member from the project (only if they were added directly)",
            tags = {"Project"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Member removed successfully"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "User is not a member of this project",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Not Found\", \"message\": \"User is not a member of this project\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Cannot remove member added through team/subteam",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Conflict\", \"message\": \"Cannot directly remove member with source TEAM. They were added through team membership.\"}"
                            )
                    )
            )
    })
    @RequiresAccessLevel({0, 1})
    public ResponseEntity<Void> removeMember(
            @Parameter(description = "Project ID", example = "1")
            @PathVariable Long projectId,
            @Parameter(description = "User ID", example = "10")
            @PathVariable Long userId) {
        
        projectService.removeMember(projectId, userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{projectId}/members")
    @Operation(
            summary = "List project members",
            description = "Get all members of a project (paginated)",
            tags = {"Project"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Members retrieved successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = Page.class)
                    )
            )
    })
    @RequiresAccessLevel({0, 1, 2})
    public ResponseEntity<Page<ProjectResponse.UserInfo>> getMembers(
            @Parameter(description = "Project ID", example = "1")
            @PathVariable Long projectId,
            @Parameter(description = "Page number (0-based)", example = "0")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Items per page", example = "10")
            @RequestParam(defaultValue = "10") int size) {
        
        Pageable pageable = PageRequest.of(page, size);
        Page<ProjectMember> members = projectMemberRepository.findByProjectId(projectId, pageable);
        
        Page<ProjectResponse.UserInfo> response = members.map(pm ->
                new ProjectResponse.UserInfo(
                        pm.getUser().getId(),
                        pm.getUser().getUsername(),
                        pm.getUser().getRealName(),
                        pm.getUser().getEmail()));
        
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{projectId}/teams")
    @Operation(
            summary = "List all teams in a project",
            description = "Get all teams belonging to this project (paginated)",
            tags = {"Project"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Teams retrieved successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = Page.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Project not found"
            )
    })
    @RequiresAccessLevel({0, 1, 2})
    public ResponseEntity<Page<TeamResponse>> getTeams(
            @Parameter(description = "Project ID", example = "1")
            @PathVariable Long projectId,
            @Parameter(description = "Page number", example = "0")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size", example = "10")
            @RequestParam(defaultValue = "10") int size) {
        
        // Verify project exists
        projectService.getProjectById(projectId);
        
        Pageable pageable = PageRequest.of(page, size);
        Page<Team> teams = teamRepository.findByProjectId(projectId, pageable);
        
        Page<TeamResponse> response = teams.map(team -> {
            List<TeamResponse.UserInfo> emptyMembers = Collections.emptyList();
            Page<TeamResponse.UserInfo> emptyPage = new org.springframework.data.domain.PageImpl<>(
                    emptyMembers, PageRequest.of(0, 10), 0);
            return new TeamResponse(team, Collections.emptyList(), emptyPage);
        });
        
        return ResponseEntity.ok(response);
    }
}
