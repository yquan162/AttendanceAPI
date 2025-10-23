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
public class SubteamService {
    private final SubteamRepository subteamRepository;
    private final UserRepository userRepository;
    private final SubteamCoLeadRepository subteamCoLeadRepository;
    private final SubteamMemberRepository subteamMemberRepository;
    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final ProjectService projectService;

    @Autowired
    public SubteamService(
            SubteamRepository subteamRepository,
            UserRepository userRepository,
            SubteamCoLeadRepository subteamCoLeadRepository,
            SubteamMemberRepository subteamMemberRepository,
            TeamRepository teamRepository,
            TeamMemberRepository teamMemberRepository,
            ProjectService projectService) {
        this.subteamRepository = subteamRepository;
        this.userRepository = userRepository;
        this.subteamCoLeadRepository = subteamCoLeadRepository;
        this.subteamMemberRepository = subteamMemberRepository;
        this.teamRepository = teamRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.projectService = projectService;
    }

    @Transactional
    public Subteam createSubteam(String name, String description, Long teamId) {
        // Team is now REQUIRED
        if (teamId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Team ID is required");
        }

        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team not found"));

        // Check if a subteam with the same name already exists within this team
        if (subteamRepository.existsByTeamIdAndNameIgnoreCase(teamId, name)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A subteam with the name '" + name + "' already exists in this team"
            );
        }

        Subteam subteam = new Subteam();
        subteam.setName(name);
        subteam.setDescription(description);
        subteam.setTeam(team);
        subteam.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        return subteamRepository.save(subteam);
    }

    // --- Validation Helper Methods ---

    /**
     * Checks if the user is already a Lead of ANY subteam.
     */
    private void validateNotLeadAnywhere(Long userId, String attemptedRole) {
        List<Subteam> leadingSubteams = subteamRepository.findByLeadId(userId);
        if (!leadingSubteams.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "User is already a lead of subteam '" + leadingSubteams.get(0).getName() +
                            "' and cannot be assigned as " + attemptedRole);
        }
    }

    /**
     * Checks if the user is already a Co-Lead of ANY subteam.
     */
    private void validateNotCoLeadAnywhere(Long userId, String attemptedRole) {
        List<SubteamCoLead> coLeadingRoles = subteamCoLeadRepository.findByUserId(userId);
        if (!coLeadingRoles.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "User is already a co-lead of subteam '" + coLeadingRoles.get(0).getSubteam().getName() +
                            "' and cannot be assigned as " + attemptedRole);
        }
    }

    /**
     * Checks if the user is already a Co-Lead of ANY subteam OTHER THAN the targetSubteamId.
     */
    private void validateNotCoLeadInOtherTeams(Long userId, Long targetSubteamId, String attemptedRole) {
        List<SubteamCoLead> coLeadingRoles = subteamCoLeadRepository.findByUserId(userId);
        boolean isCoLeadElsewhere = coLeadingRoles.stream()
                .anyMatch(cl -> !cl.getSubteam().getId().equals(targetSubteamId));
        if (isCoLeadElsewhere) {
            SubteamCoLead otherRole = coLeadingRoles.stream()
                    .filter(cl -> !cl.getSubteam().getId().equals(targetSubteamId)).findFirst().get();
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "User is already a co-lead of subteam '" + otherRole.getSubteam().getName() +
                            "' and cannot be assigned as " + attemptedRole + " in another team.");
        }
    }


    /**
     * Checks if the user holds the specified role OR a higher precedence role (Lead > Co-Lead > Member)
     * within the TARGET subteam.
     */
    private void validateNoConflictingRoleInTargetTeam(Long subteamId, Long userId, String attemptedRole) {
        Subteam subteam = subteamRepository.findById(subteamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subteam not found"));

        // Check if user is Lead in this team
        if (subteam.getLead() != null && subteam.getLead().getId().equals(userId)) {
            if (!attemptedRole.equals("lead")) { // Allow re-assigning lead to the same person
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "User is already the lead of this subteam and cannot be assigned as " + attemptedRole);
            }
        }

        // Check if user is Co-Lead in this team
        if (subteamCoLeadRepository.existsBySubteamIdAndUserId(subteamId, userId)) {
            if (!attemptedRole.equals("co-lead")) { // Allow re-assigning co-lead
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "User is already a co-lead of this subteam and cannot be assigned as " + attemptedRole);
            }
        }

        // Check if user is Member in this team
        if (subteamMemberRepository.existsBySubteamIdAndUserId(subteamId, userId)) {
            if (!attemptedRole.equals("member")) { // Allow re-assigning member
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "User is already a member of this subteam and cannot be assigned as " + attemptedRole);
            }
        }
    }

    // --- Assignment Methods ---

    @Transactional
    public void assignLead(Long subteamId, Long userId) {
        Subteam subteam = subteamRepository.findById(subteamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subteam not found"));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        // Rule: Cannot be Lead if already Lead anywhere
        validateNotLeadAnywhere(userId, "lead");
        // Rule: Cannot be Lead if already Co-Lead anywhere
        validateNotCoLeadAnywhere(userId, "lead");
        // Rule: Cannot be Lead if already Member of the target team
        if (subteamMemberRepository.existsBySubteamIdAndUserId(subteamId, userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "User is already a member of this subteam and cannot be assigned as lead");
        }
        // Rule: Cannot be Lead if already Co-Lead of the target team
        if (subteamCoLeadRepository.existsBySubteamIdAndUserId(subteamId, userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "User is already a co-lead of this subteam and cannot be assigned as lead");
        }


        // If user was Co-Lead or Member of THIS team, remove those roles (handled implicitly by setting lead)
        // Note: The DB constraints might require explicit removal first if ON DELETE isn't CASCADE/SET NULL appropriately
        // For safety, let's remove explicitly if they exist in this team:
        removeCoLeadIfExists(subteamId, userId);
        removeMemberIfExists(subteamId, userId);


        subteam.setLead(user);
        subteamRepository.save(subteam);

        // UPWARD PROPAGATION: Add to team and project
        propagateUpward(subteam, userId);
    }

    @Transactional
    public void addCoLead(Long subteamId, Long userId) {
        Subteam subteam = subteamRepository.findById(subteamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subteam not found"));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        // Rule: Cannot be Co-Lead if already Lead anywhere
        validateNotLeadAnywhere(userId, "co-lead");
        // Rule: Cannot be Co-Lead if already Co-Lead in another team
        validateNotCoLeadInOtherTeams(userId, subteamId, "co-lead");
        // Rule: Cannot be Co-Lead if already Lead/Co-Lead/Member of the target team
        validateNoConflictingRoleInTargetTeam(subteamId, userId, "co-lead");

        // If user was Member of THIS team, remove that role
        removeMemberIfExists(subteamId, userId);

        SubteamCoLead coLead = new SubteamCoLead();
        coLead.setSubteam(subteam);
        coLead.setUser(user);
        // Ensure ID is set if using composite key manually (Lombok might handle this)
        coLead.setId(new SubteamUserId(subteamId, userId));
        subteamCoLeadRepository.save(coLead);

        // UPWARD PROPAGATION: Add to team and project
        propagateUpward(subteam, userId);
    }

    @Transactional
    public void addMember(Long subteamId, Long userId) {
        Subteam subteam = subteamRepository.findById(subteamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subteam not found"));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        // Rule: Cannot be Member if already Lead of the target team
        if (subteam.getLead() != null && subteam.getLead().getId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "User is the lead of this subteam and cannot be added as member");
        }
        // Rule: Cannot be Member if already Co-Lead of the target team
        if (subteamCoLeadRepository.existsBySubteamIdAndUserId(subteamId, userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "User is already a co-lead of this subteam and cannot be added as member");
        }
        // Rule: Cannot be Member if already Member of the target team
        if (subteamMemberRepository.existsBySubteamIdAndUserId(subteamId, userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "User is already a member of this subteam");
        }

        // Note: User CAN be a member here even if they are Co-Lead of ANOTHER team.

        SubteamMember member = new SubteamMember();
        member.setSubteam(subteam);
        member.setUser(user);
        // Ensure ID is set if using composite key manually
        member.setId(new SubteamUserId(subteamId, userId));
        subteamMemberRepository.save(member);

        // UPWARD PROPAGATION: Add to team and project
        propagateUpward(subteam, userId);
    }

    // --- Removal Methods ---
    @Transactional
    public void deleteSubteam(Long subteamId) {
        Subteam subteam = subteamRepository.findById(subteamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subteam not found"));
        // Cascade deletion will handle:
        // - SubteamCoLead (orphanRemoval = true)
        // - SubteamMember (orphanRemoval = true)
        // - Subtasks (via database CASCADE or JPA cascade if configured)
        subteamRepository.delete(subteam);
    }

    @Transactional
    public void removeLead(Long subteamId) {
        Subteam subteam = subteamRepository.findById(subteamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subteam not found"));
        // Simply set lead to null
        subteam.setLead(null);
        subteamRepository.save(subteam);
    }

    @Transactional
    public void removeCoLead(Long subteamId, Long userId) {
        if (!subteamCoLeadRepository.existsBySubteamIdAndUserId(subteamId, userId)) {
            // Don't throw error if not found, just return silently or log
            // throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User is not a co-lead of this subteam");
            return;
        }
        SubteamUserId id = new SubteamUserId(subteamId, userId);
        subteamCoLeadRepository.deleteById(id);
    }

    // Helper to remove co-lead only if they exist in the target team
    private void removeCoLeadIfExists(Long subteamId, Long userId) {
        if (subteamCoLeadRepository.existsBySubteamIdAndUserId(subteamId, userId)) {
            SubteamUserId id = new SubteamUserId(subteamId, userId);
            subteamCoLeadRepository.deleteById(id);
        }
    }

    @Transactional
    public void removeMember(Long subteamId, Long userId) {
        if (!subteamMemberRepository.existsBySubteamIdAndUserId(subteamId, userId)) {
            // Don't throw error if not found, just return silently or log
            // throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User is not a member of this subteam");
            return;
        }
        SubteamUserId id = new SubteamUserId(subteamId, userId);
        subteamMemberRepository.deleteById(id);
    }

    // Helper to remove member only if they exist in the target team
    private void removeMemberIfExists(Long subteamId, Long userId) {
        if (subteamMemberRepository.existsBySubteamIdAndUserId(subteamId, userId)) {
            SubteamUserId id = new SubteamUserId(subteamId, userId);
            subteamMemberRepository.deleteById(id);
        }
    }

    // --- UPWARD PROPAGATION ---

    // ==================== TEAM REASSIGNMENT ====================

    @Transactional
    public void reassignToTeam(Long subteamId, Long newTeamId) {
        Subteam subteam = subteamRepository.findById(subteamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subteam not found"));
        Team newTeam = teamRepository.findById(newTeamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team not found"));

        Team oldTeam = subteam.getTeam();
        
        // Check name uniqueness in new team
        if (subteamRepository.existsByTeamIdAndNameIgnoreCase(newTeamId, subteam.getName())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A subteam with the name '" + subteam.getName() + "' already exists in the target team"
            );
        }

        // Update the team reference
        subteam.setTeam(newTeam);
        subteamRepository.save(subteam);

        // Propagate all subteam members to new team and project (if exists)
        if (subteam.getLead() != null) {
            propagateUpward(subteam, subteam.getLead().getId());
        }
        
        List<SubteamCoLead> coLeads = subteamCoLeadRepository.findCoLeadsBySubteamId(subteamId);
        for (SubteamCoLead coLead : coLeads) {
            propagateUpward(subteam, coLead.getUser().getId());
        }
        
        List<SubteamMember> members = subteamMemberRepository.findBySubteamId(subteamId);
        for (SubteamMember member : members) {
            propagateUpward(subteam, member.getUser().getId());
        }
    }

    // ==================== PROPAGATION HELPERS ====================

    /**
     * PROPAGATION RULE: When adding someone to a subteam, automatically add them to:
     * 1. The parent team (if not already a member)
     * 2. The project (if the team has a project and user not already a member)
     */
    private void propagateUpward(Subteam subteam, Long userId) {
        Team team = subteam.getTeam();
        if (team == null) {
            return; // Should never happen due to NOT NULL constraint, but defensive
        }

        // Add to team if not already a member (and not lead/co-lead)
        if (!teamMemberRepository.existsByTeamIdAndUserId(team.getId(), userId)) {
            // Check if they're already a lead or co-lead of the team
            boolean isTeamLead = team.getLead() != null && team.getLead().getId().equals(userId);
            boolean isTeamCoLead = teamMemberRepository.existsByTeamIdAndUserId(team.getId(), userId);

            // Only add as member if they don't have a higher role
            if (!isTeamLead && !isTeamCoLead) {
                // Note: We're not calling TeamService.addMember to avoid circular dependency issues
                // and because this is automatic propagation, not explicit membership
                // Just add them silently
                TeamMember teamMember = new TeamMember();
                teamMember.setTeam(team);
                User user = userRepository.findById(userId)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
                teamMember.setUser(user);
                teamMember.setId(new TeamUserId(team.getId(), userId));
                teamMemberRepository.save(teamMember);
            }
        }

        // Add to project if team has a project
        if (team.getProject() != null) {
            projectService.addMemberIfNotExists(team.getProject().getId(), userId, ProjectMemberSource.SUBTEAM);
        }
    }
}
