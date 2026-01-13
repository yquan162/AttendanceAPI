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
import org.somtech.model.request.CreateTeamRequest;
import org.somtech.model.request.UpdateTeamRequest;
import org.somtech.model.response.*;
import org.somtech.repository.*;
import org.somtech.security.RequiresAccessLevel;
import org.somtech.service.TeamService;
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
@RequestMapping("/api/v1/teams")
@Tag(name = "Team", description = "Team management operations")
@RequiresAccessLevel({0, 1, 2})
@SecurityRequirement(name = "Bearer Authentication")
public class TeamController {

    private final TeamService teamService;
    private final TeamRepository teamRepository;
    private final TeamCoLeadRepository teamCoLeadRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final SubteamRepository subteamRepository;

    @Autowired
    public TeamController(
            TeamService teamService,
            TeamRepository teamRepository,
            TeamCoLeadRepository teamCoLeadRepository,
            TeamMemberRepository teamMemberRepository,
            SubteamRepository subteamRepository) {
        this.teamService = teamService;
        this.teamRepository = teamRepository;
        this.teamCoLeadRepository = teamCoLeadRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.subteamRepository = subteamRepository;
    }

    @PostMapping
    @Operation(summary = "Create a new team", description = "Creates a new team with optional project assignment", tags = {"Team"})
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Team created successfully",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = TeamResponse.class),
                            examples = @ExampleObject(value = """
                            {
                              "name": "Engineering Team",
                              "description": "Main engineering team"
                            }
                            """))),
            @ApiResponse(responseCode = "409", description = "Team name already exists")
    })
    @RequiresAccessLevel({0, 1})
    public ResponseEntity<TeamResponse> createTeam(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "Team creation request",
                    required = true,
                    content = @Content(
                            examples = {
                                    @ExampleObject(name = "Without project", value = """
                                            {
                                              "name": "Engineering Team",
                                              "description": "Main engineering team"
                                            }
                                            """),
                                    @ExampleObject(name = "With project", value = """
                                            {
                                              "name": "Engineering Team",
                                              "description": "Main engineering team",
                                              "projectId": 1
                                            }
                                            """)
                            }
                    )
            )
            @Valid @RequestBody CreateTeamRequest request) {
        Team team = teamService.createTeam(request.name(), request.description(), request.projectId());

        // Fetch co-leads for the newly created team (will be empty initially but consistent structure)
        List<TeamResponse.UserInfo> coLeads = teamCoLeadRepository.findCoLeadsByTeamId(team.getId()).stream()
                .map(tcl -> new TeamResponse.UserInfo(tcl.getUser().getId(), tcl.getUser().getUsername(),
                        tcl.getUser().getRealName(), tcl.getUser().getEmail()))
                .collect(Collectors.toList());

        List<TeamResponse.UserInfo> emptyMembers = Collections.emptyList();
        Page<TeamResponse.UserInfo> emptyPage = new org.springframework.data.domain.PageImpl<>(
                emptyMembers, PageRequest.of(0, 10), 0);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new TeamResponse(team, coLeads, emptyPage));
    }

    @GetMapping
    @Operation(summary = "List all teams", description = "Retrieve a paginated list of all teams", tags = {"Team"})
    @RequiresAccessLevel(4) //allow users to list all teams
    public ResponseEntity<Page<TeamResponse>> getAllTeams(
            @Parameter(description = "Page number", example = "0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size", example = "10") @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<Team> teams = teamRepository.findAll(pageable);
        Page<TeamResponse> response = teams.map(team -> {
            // Fetch co-leads for each team
            List<TeamResponse.UserInfo> coLeads = teamCoLeadRepository.findCoLeadsByTeamId(team.getId()).stream()
                    .map(tcl -> new TeamResponse.UserInfo(tcl.getUser().getId(), tcl.getUser().getUsername(),
                            tcl.getUser().getRealName(), tcl.getUser().getEmail()))
                    .collect(Collectors.toList());

            List<TeamResponse.UserInfo> emptyMembers = Collections.emptyList();
            Page<TeamResponse.UserInfo> emptyPage = new org.springframework.data.domain.PageImpl<>(
                    emptyMembers, PageRequest.of(0, 10), 0);
            return new TeamResponse(team, coLeads, emptyPage);
        });
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get team by ID", description = "Retrieve a specific team", tags = {"Team"})
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Team found"),
            @ApiResponse(responseCode = "404", description = "Team not found")
    })
    @RequiresAccessLevel(4) //allow users to get team details
    public ResponseEntity<TeamResponse> getTeamById(
            @Parameter(description = "Team ID", example = "1") @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Team team = teamService.getTeamById(id);
        List<TeamResponse.UserInfo> coLeads = teamCoLeadRepository.findCoLeadsByTeamId(id).stream()
                .map(tcl -> new TeamResponse.UserInfo(tcl.getUser().getId(), tcl.getUser().getUsername(),
                        tcl.getUser().getRealName(), tcl.getUser().getEmail())).collect(Collectors.toList());
        Pageable pageable = PageRequest.of(page, size);
        Page<TeamMember> membersPage = teamMemberRepository.findByTeamId(id, pageable);
        Page<TeamResponse.UserInfo> members = membersPage.map(tm -> new TeamResponse.UserInfo(
                tm.getUser().getId(), tm.getUser().getUsername(), tm.getUser().getRealName(), tm.getUser().getEmail()));
        return ResponseEntity.ok(new TeamResponse(team, coLeads, members));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update team", description = "Update team details", tags = {"Team"})
    @RequiresAccessLevel({0, 1})
    public ResponseEntity<TeamResponse> updateTeam(@PathVariable Long id, @Valid @RequestBody UpdateTeamRequest request) {
        Team team = teamService.updateTeam(id, request.name(), request.description());

        // Fetch co-leads for the updated team
        List<TeamResponse.UserInfo> coLeads = teamCoLeadRepository.findCoLeadsByTeamId(id).stream()
                .map(tcl -> new TeamResponse.UserInfo(tcl.getUser().getId(), tcl.getUser().getUsername(),
                        tcl.getUser().getRealName(), tcl.getUser().getEmail()))
                .collect(Collectors.toList());

        List<TeamResponse.UserInfo> emptyMembers = Collections.emptyList();
        Page<TeamResponse.UserInfo> emptyPage = new org.springframework.data.domain.PageImpl<>(
                emptyMembers, PageRequest.of(0, 10), 0);
        return ResponseEntity.ok(new TeamResponse(team, coLeads, emptyPage));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete team", description = "Delete a team (only if no subteams)", tags = {"Team"})
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Team deleted"),
            @ApiResponse(responseCode = "409", description = "Team has subteams")
    })
    @RequiresAccessLevel({0, 1})
    public ResponseEntity<Void> deleteTeam(@PathVariable Long id) {
        teamService.deleteTeam(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{teamId}/lead/{userId}")
    @Operation(summary = "Assign team lead", description = "Assign a lead to the team", tags = {"Team"})
    @RequiresAccessLevel({0, 1})
    public ResponseEntity<Void> assignLead(@PathVariable Long teamId, @PathVariable Long userId) {
        teamService.assignLead(teamId, userId);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @DeleteMapping("/{teamId}/lead")
    @Operation(summary = "Remove team lead", tags = {"Team"})
    @RequiresAccessLevel({0, 1})
    public ResponseEntity<Void> removeLead(@PathVariable Long teamId) {
        teamService.removeLead(teamId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{teamId}/co-leads/{userId}")
    @Operation(summary = "Add team co-lead", tags = {"Team"})
    @RequiresAccessLevel({0, 1})
    public ResponseEntity<Void> addCoLead(@PathVariable Long teamId, @PathVariable Long userId) {
        teamService.addCoLead(teamId, userId);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @DeleteMapping("/{teamId}/co-leads/{userId}")
    @Operation(summary = "Remove team co-lead", tags = {"Team"})
    @RequiresAccessLevel({0, 1})
    public ResponseEntity<Void> removeCoLead(@PathVariable Long teamId, @PathVariable Long userId) {
        teamService.removeCoLead(teamId, userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{teamId}/co-leads")
    @Operation(summary = "List team co-leads", tags = {"Team"})
    @RequiresAccessLevel({0, 1, 2})
    public ResponseEntity<List<TeamResponse.UserInfo>> getCoLeads(@PathVariable Long teamId) {
        List<TeamResponse.UserInfo> coLeads = teamCoLeadRepository.findCoLeadsByTeamId(teamId).stream()
                .map(tcl -> new TeamResponse.UserInfo(tcl.getUser().getId(), tcl.getUser().getUsername(),
                        tcl.getUser().getRealName(), tcl.getUser().getEmail())).collect(Collectors.toList());
        return ResponseEntity.ok(coLeads);
    }

    @PostMapping("/{teamId}/members/{userId}")
    @Operation(summary = "Add team member", description = "Add a member to the team (auto-propagates to project)", tags = {"Team"})
    @RequiresAccessLevel({0, 1})
    public ResponseEntity<Void> addMember(@PathVariable Long teamId, @PathVariable Long userId) {
        teamService.addMember(teamId, userId);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @DeleteMapping("/{teamId}/members/{userId}")
    @Operation(summary = "Remove team member", description = "Remove member from team (cascades to subteams)", tags = {"Team"})
    @RequiresAccessLevel({0, 1})
    public ResponseEntity<Void> removeMember(@PathVariable Long teamId, @PathVariable Long userId) {
        teamService.removeMember(teamId, userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{teamId}/members")
    @Operation(summary = "List team members", tags = {"Team"})
    @RequiresAccessLevel({0, 1, 2})
    public ResponseEntity<Page<TeamResponse.UserInfo>> getMembers(
            @PathVariable Long teamId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<TeamMember> membersPage = teamMemberRepository.findByTeamId(teamId, pageable);
        Page<TeamResponse.UserInfo> response = membersPage.map(tm -> new TeamResponse.UserInfo(
                tm.getUser().getId(), tm.getUser().getUsername(), tm.getUser().getRealName(), tm.getUser().getEmail()));
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{teamId}/project/{projectId}")
    @Operation(summary = "Assign team to project", description = "Assign team to project (propagates all members)", tags = {"Team"})
    @RequiresAccessLevel({0, 1})
    public ResponseEntity<Void> assignToProject(@PathVariable Long teamId, @PathVariable Long projectId) {
        teamService.assignToProject(teamId, projectId);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{teamId}/project")
    @Operation(summary = "Remove team from project", tags = {"Team"})
    @RequiresAccessLevel({0, 1})
    public ResponseEntity<Void> removeFromProject(@PathVariable Long teamId) {
        teamService.removeFromProject(teamId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{teamId}/subteams")
    @Operation(
            summary = "List all subteams in a team",
            description = "Get all subteams belonging to this team (paginated)",
            tags = {"Team"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Subteams retrieved successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = Page.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Team not found"
            )
    })
    @RequiresAccessLevel({0, 1, 2})
    public ResponseEntity<Page<SubteamResponse>> getSubteams(
            @Parameter(description = "Team ID", example = "1")
            @PathVariable Long teamId,
            @Parameter(description = "Page number", example = "0")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size", example = "10")
            @RequestParam(defaultValue = "10") int size) {

        // Verify team exists
        teamService.getTeamById(teamId);

        Pageable pageable = PageRequest.of(page, size);
        List<Subteam> subteamsList = subteamRepository.findByTeamId(teamId);

        // Convert list to page
        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), subteamsList.size());

        List<Subteam> pageContent = subteamsList.subList(start, Math.min(end, subteamsList.size()));
        Page<Subteam> subteamsPage = new org.springframework.data.domain.PageImpl<>(
                pageContent, pageable, subteamsList.size());

        // Keep co-leads and members empty as requested
        Page<SubteamResponse> response = subteamsPage.map(subteam -> {
            List<SubteamResponse.UserInfo> emptyMembers = Collections.emptyList();
            Page<SubteamResponse.UserInfo> emptyPage = new org.springframework.data.domain.PageImpl<>(
                    emptyMembers, PageRequest.of(0, 10), 0);
            return new SubteamResponse(subteam, Collections.emptyList(), emptyPage);
        });

        return ResponseEntity.ok(response);
    }
}