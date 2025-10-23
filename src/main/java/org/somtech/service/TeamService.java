package org.somtech.service;

import org.somtech.model.entity.*;
import org.somtech.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

@Service
public class TeamService {
    private final TeamRepository teamRepository;
    private final UserRepository userRepository;
    private final TeamCoLeadRepository teamCoLeadRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final ProjectRepository projectRepository;
    private final ProjectService projectService;
    private final SubteamRepository subteamRepository;
    private final SubteamMemberRepository subteamMemberRepository;

    @Autowired
    public TeamService(
            TeamRepository teamRepository,
            UserRepository userRepository,
            TeamCoLeadRepository teamCoLeadRepository,
            TeamMemberRepository teamMemberRepository,
            ProjectRepository projectRepository,
            ProjectService projectService,
            SubteamRepository subteamRepository,
            SubteamMemberRepository subteamMemberRepository) {
        this.teamRepository = teamRepository;
        this.userRepository = userRepository;
        this.teamCoLeadRepository = teamCoLeadRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.projectRepository = projectRepository;
        this.projectService = projectService;
        this.subteamRepository = subteamRepository;
        this.subteamMemberRepository = subteamMemberRepository;
    }

    // ==================== TEAM CRUD ====================

    @Transactional
    public Team createTeam(String name, String description, Long projectId) {
        // Validate name uniqueness based on context
        validateTeamNameUniqueness(name, projectId);

        Team team = new Team();
        team.setName(name);
        team.setDescription(description);
        team.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));

        // Set project if provided
        if (projectId != null) {
            Project project = projectRepository.findById(projectId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found"));
            team.setProject(project);
        }

        return teamRepository.save(team);
    }

    @Transactional(readOnly = true)
    public Team getTeamById(Long teamId) {
        return teamRepository.findById(teamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team not found"));
    }

    @Transactional
    public Team updateTeam(Long teamId, String name, String description) {
        Team team = getTeamById(teamId);

        // If name is being changed, check for conflicts
        if (name != null && !name.equals(team.getName())) {
            validateTeamNameUniqueness(name, team.getProject() != null ? team.getProject().getId() : null);
            team.setName(name);
        }

        if (description != null) {
            team.setDescription(description);
        }

        return teamRepository.save(team);
    }

    @Transactional
    public void deleteTeam(Long teamId) {
        Team team = getTeamById(teamId);

        // Check if team has subteams
        if (teamRepository.hasSubteams(teamId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot delete team with existing subteams. Remove or reassign subteams first."
            );
        }

        teamRepository.delete(team);
    }

    // ==================== VALIDATION HELPERS ====================

    private void validateTeamNameUniqueness(String name, Long projectId) {
        if (projectId != null) {
            // Team is part of a project - check uniqueness within project
            if (teamRepository.existsByProjectIdAndNameIgnoreCase(projectId, name)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "A team with the name '" + name + "' already exists in this project"
                );
            }
        } else {
            // Team has no project - check global uniqueness
            if (teamRepository.existsByProjectIdIsNullAndNameIgnoreCase(name)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "A team with the name '" + name + "' already exists"
                );
            }
        }
    }

    /**
     * Checks if the user is already a Lead of ANY team.
     */
    private void validateNotLeadAnywhere(Long userId, String attemptedRole) {
        List<Team> leadingTeams = teamRepository.findByLeadId(userId);
        if (!leadingTeams.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "User is already a lead of team '" + leadingTeams.get(0).getName() +
                            "' and cannot be assigned as " + attemptedRole);
        }
    }

    /**
     * Checks if the user is already a Co-Lead of ANY team.
     */
    private void validateNotCoLeadAnywhere(Long userId, String attemptedRole) {
        List<TeamCoLead> coLeadingRoles = teamCoLeadRepository.findByUserId(userId);
        if (!coLeadingRoles.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "User is already a co-lead of team '" + coLeadingRoles.get(0).getTeam().getName() +
                            "' and cannot be assigned as " + attemptedRole);
        }
    }

    /**
     * Checks if the user is already a Co-Lead of ANY team OTHER THAN the targetTeamId.
     */
    private void validateNotCoLeadInOtherTeams(Long userId, Long targetTeamId, String attemptedRole) {
        List<TeamCoLead> coLeadingRoles = teamCoLeadRepository.findByUserId(userId);
        boolean isCoLeadElsewhere = coLeadingRoles.stream()
                .anyMatch(cl -> !cl.getTeam().getId().equals(targetTeamId));
        if (isCoLeadElsewhere) {
            TeamCoLead otherRole = coLeadingRoles.stream()
                    .filter(cl -> !cl.getTeam().getId().equals(targetTeamId)).findFirst().get();
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "User is already a co-lead of team '" + otherRole.getTeam().getName() +
                            "' and cannot be assigned as " + attemptedRole + " in another team.");
        }
    }

    /**
     * Checks if the user holds a conflicting role within the TARGET team.
     */
    private void validateNoConflictingRoleInTargetTeam(Long teamId, Long userId, String attemptedRole) {
        Team team = getTeamById(teamId);

        // Check if user is Lead in this team
        if (team.getLead() != null && team.getLead().getId().equals(userId)) {
            if (!attemptedRole.equals("lead")) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "User is already the lead of this team and cannot be assigned as " + attemptedRole);
            }
        }

        // Check if user is Co-Lead in this team
        if (teamCoLeadRepository.existsByTeamIdAndUserId(teamId, userId)) {
            if (!attemptedRole.equals("co-lead")) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "User is already a co-lead of this team and cannot be assigned as " + attemptedRole);
            }
        }

        // Check if user is Member in this team
        if (teamMemberRepository.existsByTeamIdAndUserId(teamId, userId)) {
            if (!attemptedRole.equals("member")) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "User is already a member of this team and cannot be assigned as " + attemptedRole);
            }
        }
    }

    // ==================== LEAD MANAGEMENT ====================

    @Transactional
    public void assignLead(Long teamId, Long userId) {
        Team team = getTeamById(teamId);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        // Rule: Cannot be Lead if already Lead anywhere
        validateNotLeadAnywhere(userId, "lead");
        // Rule: Cannot be Lead if already Co-Lead anywhere
        validateNotCoLeadAnywhere(userId, "lead");
        // Rule: Cannot be Lead if already Member of the target team
        if (teamMemberRepository.existsByTeamIdAndUserId(teamId, userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "User is already a member of this team and cannot be assigned as lead");
        }
        // Rule: Cannot be Lead if already Co-Lead of the target team
        if (teamCoLeadRepository.existsByTeamIdAndUserId(teamId, userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "User is already a co-lead of this team and cannot be assigned as lead");
        }

        // Remove conflicting roles in this team
        removeCoLeadIfExists(teamId, userId);
        removeMemberIfExists(teamId, userId);

        // Set as lead
        team.setLead(user);
        teamRepository.save(team);

        // Propagate to project if team belongs to one
        propagateUpward(teamId, userId, ProjectMemberSource.TEAM);
    }

    @Transactional
    public void removeLead(Long teamId) {
        Team team = getTeamById(teamId);
        team.setLead(null);
        teamRepository.save(team);
    }

    // ==================== CO-LEAD MANAGEMENT ====================

    @Transactional
    public void addCoLead(Long teamId, Long userId) {
        Team team = getTeamById(teamId);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        // Rule: Cannot be Co-Lead if already Lead anywhere
        validateNotLeadAnywhere(userId, "co-lead");
        // Rule: Cannot be Co-Lead if already Co-Lead in another team
        validateNotCoLeadInOtherTeams(userId, teamId, "co-lead");
        // Rule: Cannot be Co-Lead if already Lead/Co-Lead/Member of the target team
        validateNoConflictingRoleInTargetTeam(teamId, userId, "co-lead");

        // Remove member role if exists
        removeMemberIfExists(teamId, userId);

        // Add as co-lead
        TeamCoLead coLead = new TeamCoLead();
        coLead.setTeam(team);
        coLead.setUser(user);
        coLead.setId(new TeamUserId(teamId, userId));
        teamCoLeadRepository.save(coLead);

        // Propagate to project if team belongs to one
        propagateUpward(teamId, userId, ProjectMemberSource.TEAM);
    }

    @Transactional
    public void removeCoLead(Long teamId, Long userId) {
        if (!teamCoLeadRepository.existsByTeamIdAndUserId(teamId, userId)) {
            return; // Silently return if not a co-lead
        }
        TeamUserId id = new TeamUserId(teamId, userId);
        teamCoLeadRepository.deleteById(id);
    }

    private void removeCoLeadIfExists(Long teamId, Long userId) {
        if (teamCoLeadRepository.existsByTeamIdAndUserId(teamId, userId)) {
            TeamUserId id = new TeamUserId(teamId, userId);
            teamCoLeadRepository.deleteById(id);
        }
    }

    // ==================== MEMBER MANAGEMENT ====================

    @Transactional
    public void addMember(Long teamId, Long userId) {
        Team team = getTeamById(teamId);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        // Rule: Cannot be Member if already Lead of the target team
        if (team.getLead() != null && team.getLead().getId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "User is the lead of this team and cannot be added as member");
        }
        // Rule: Cannot be Member if already Co-Lead of the target team
        if (teamCoLeadRepository.existsByTeamIdAndUserId(teamId, userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "User is already a co-lead of this team and cannot be added as member");
        }
        // Rule: Cannot be Member if already Member of the target team
        if (teamMemberRepository.existsByTeamIdAndUserId(teamId, userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "User is already a member of this team");
        }

        // Add as member
        TeamMember member = new TeamMember();
        member.setTeam(team);
        member.setUser(user);
        member.setId(new TeamUserId(teamId, userId));
        teamMemberRepository.save(member);

        // Propagate to project if team belongs to one
        propagateUpward(teamId, userId, ProjectMemberSource.TEAM);
    }

    @Transactional
    public void removeMember(Long teamId, Long userId) {
        if (!teamMemberRepository.existsByTeamIdAndUserId(teamId, userId)) {
            return; // Silently return if not a member
        }

        // CASCADE RULE: Remove user from all subteams in this team
        cascadeRemovalToSubteams(teamId, userId);

        // Remove from team
        TeamUserId id = new TeamUserId(teamId, userId);
        teamMemberRepository.deleteById(id);

        // Remove from project if applicable
        Team team = getTeamById(teamId);
        if (team.getProject() != null) {
            projectService.removeMemberBySource(team.getProject().getId(), userId, ProjectMemberSource.TEAM);
        }
    }

    private void removeMemberIfExists(Long teamId, Long userId) {
        if (teamMemberRepository.existsByTeamIdAndUserId(teamId, userId)) {
            TeamUserId id = new TeamUserId(teamId, userId);
            teamMemberRepository.deleteById(id);
        }
    }

    // ==================== PROJECT ASSIGNMENT ====================

    @Transactional
    public void assignToProject(Long teamId, Long projectId) {
        Team team = getTeamById(teamId);
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found"));

        // Check name uniqueness within the project
        if (teamRepository.existsByProjectIdAndNameIgnoreCase(projectId, team.getName())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A team with the name '" + team.getName() + "' already exists in this project"
            );
        }

        team.setProject(project);
        teamRepository.save(team);

        // Propagate all team members to project
        propagateAllTeamMembersToProject(teamId, projectId);
    }

    @Transactional
    public void removeFromProject(Long teamId) {
        Team team = getTeamById(teamId);
        if (team.getProject() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Team is not assigned to any project");
        }

        team.setProject(null);
        teamRepository.save(team);

        // Note: We don't automatically remove members from project
        // They might have been added directly or through other teams
    }

    // ==================== PROPAGATION & CASCADE HELPERS ====================

    /**
     * Propagate membership upward to project (if team has a project).
     */
    private void propagateUpward(Long teamId, Long userId, ProjectMemberSource source) {
        Team team = getTeamById(teamId);
        if (team.getProject() != null) {
            projectService.addMemberIfNotExists(team.getProject().getId(), userId, source);
        }
    }

    /**
     * Propagate all team members (lead, co-leads, members) to the project.
     */
    private void propagateAllTeamMembersToProject(Long teamId, Long projectId) {
        Team team = getTeamById(teamId);

        // Add lead
        if (team.getLead() != null) {
            projectService.addMemberIfNotExists(projectId, team.getLead().getId(), ProjectMemberSource.TEAM);
        }

        // Add co-leads
        List<TeamCoLead> coLeads = teamCoLeadRepository.findCoLeadsByTeamId(teamId);
        for (TeamCoLead coLead : coLeads) {
            projectService.addMemberIfNotExists(projectId, coLead.getUser().getId(), ProjectMemberSource.TEAM);
        }

        // Add members
        List<TeamMember> members = teamMemberRepository.findByTeamId(teamId);
        for (TeamMember member : members) {
            projectService.addMemberIfNotExists(projectId, member.getUser().getId(), ProjectMemberSource.TEAM);
        }

        // Also propagate all subteam members
        List<Subteam> subteams = subteamRepository.findByTeamId(teamId);
        for (Subteam subteam : subteams) {
            propagateSubteamMembersToProject(subteam.getId(), projectId);
        }
    }

    /**
     * Propagate subteam members to project.
     */
    private void propagateSubteamMembersToProject(Long subteamId, Long projectId) {
        // Get all subteam members
        List<SubteamMember> subteamMembers = subteamMemberRepository.findBySubteamId(subteamId);
        for (SubteamMember subteamMember : subteamMembers) {
            projectService.addMemberIfNotExists(projectId, subteamMember.getUser().getId(), ProjectMemberSource.SUBTEAM);
        }
    }

    /**
     * CASCADE RULE: When removing a user from a team, remove them from all subteams in that team.
     */
    private void cascadeRemovalToSubteams(Long teamId, Long userId) {
        // Get all subteams in this team
        List<Subteam> subteams = subteamRepository.findByTeamId(teamId);

        for (Subteam subteam : subteams) {
            // Remove from subteam members if they are a member
            if (subteamMemberRepository.existsBySubteamIdAndUserId(subteam.getId(), userId)) {
                subteamMemberRepository.deleteById(new SubteamUserId(subteam.getId(), userId));
            }
        }
    }
}
