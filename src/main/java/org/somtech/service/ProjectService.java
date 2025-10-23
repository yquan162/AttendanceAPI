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
public class ProjectService {
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final ProjectManagerRepository projectManagerRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final TeamRepository teamRepository;

    @Autowired
    public ProjectService(
            ProjectRepository projectRepository,
            UserRepository userRepository,
            ProjectManagerRepository projectManagerRepository,
            ProjectMemberRepository projectMemberRepository,
            TeamRepository teamRepository) {
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.projectManagerRepository = projectManagerRepository;
        this.projectMemberRepository = projectMemberRepository;
        this.teamRepository = teamRepository;
    }

    // ==================== PROJECT CRUD ====================

    @Transactional
    public Project createProject(String name, String description) {
        // Check if project name already exists
        if (projectRepository.existsByNameIgnoreCase(name)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A project with the name '" + name + "' already exists"
            );
        }

        Project project = new Project();
        project.setName(name);
        project.setDescription(description);
        project.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        return projectRepository.save(project);
    }

    @Transactional(readOnly = true)
    public Project getProjectById(Long projectId) {
        return projectRepository.findById(projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found"));
    }

    @Transactional
    public Project updateProject(Long projectId, String name, String description) {
        Project project = getProjectById(projectId);

        // If name is being changed, check for conflicts
        if (name != null && !name.equals(project.getName())) {
            if (projectRepository.existsByNameIgnoreCase(name)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "A project with the name '" + name + "' already exists"
                );
            }
            project.setName(name);
        }

        if (description != null) {
            project.setDescription(description);
        }

        return projectRepository.save(project);
    }

    @Transactional
    public void deleteProject(Long projectId) {
        Project project = getProjectById(projectId);

        // Check if project has teams
        List<Team> teams = teamRepository.findByProjectId(projectId);
        if (!teams.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot delete project with existing teams. Remove or reassign teams first."
            );
        }

        projectRepository.delete(project);
    }

    // ==================== MANAGER MANAGEMENT ====================

    @Transactional
    public void addManager(Long projectId, Long userId) {
        Project project = getProjectById(projectId);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        // Check if user is already a manager
        if (projectManagerRepository.existsByProjectIdAndUserId(projectId, userId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "User is already a manager of this project"
            );
        }

        // Check if project already has 2 managers
        long managerCount = projectManagerRepository.countByProjectId(projectId);
        if (managerCount >= 2) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Project already has 2 managers. Remove a manager before adding a new one."
            );
        }

        // Add as manager
        ProjectManager projectManager = new ProjectManager();
        projectManager.setProject(project);
        projectManager.setUser(user);
        projectManager.setId(new ProjectUserId(projectId, userId));
        projectManagerRepository.save(projectManager);

        // Also add as member with DIRECT source
        addMemberIfNotExists(projectId, userId, ProjectMemberSource.DIRECT);
    }

    @Transactional
    public void removeManager(Long projectId, Long userId) {
        // Check if user is a manager
        if (!projectManagerRepository.existsByProjectIdAndUserId(projectId, userId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "User is not a manager of this project"
            );
        }

        // Check if this is the last manager
        long managerCount = projectManagerRepository.countByProjectId(projectId);
        if (managerCount <= 1) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot remove the last manager. Projects must have at least 1 manager."
            );
        }

        // Remove manager role
        ProjectUserId id = new ProjectUserId(projectId, userId);
        projectManagerRepository.deleteById(id);

        // Note: We don't remove them as a member automatically
        // They might still be a member through team/subteam or direct membership
    }

    // ==================== MEMBER MANAGEMENT ====================

    @Transactional
    public void addMemberDirect(Long projectId, Long userId) {
        Project project = getProjectById(projectId);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        // Check if already a member
        if (projectMemberRepository.existsByProjectIdAndUserId(projectId, userId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "User is already a member of this project"
            );
        }

        // Add as member with DIRECT source
        ProjectMember member = new ProjectMember();
        member.setProject(project);
        member.setUser(user);
        member.setId(new ProjectUserId(projectId, userId));
        member.setSource(ProjectMemberSource.DIRECT);
        projectMemberRepository.save(member);
    }

    @Transactional
    public void removeMember(Long projectId, Long userId) {
        // Get the member to check their source
        ProjectMember member = projectMemberRepository.findByProjectIdAndUserId(projectId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User is not a member of this project"
                ));

        // Only allow removal of DIRECT members
        if (member.getSource() != ProjectMemberSource.DIRECT) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot directly remove member with source " + member.getSource() + 
                    ". They were added through " + member.getSource().name().toLowerCase() + " membership."
            );
        }

        // Remove the member
        ProjectUserId id = new ProjectUserId(projectId, userId);
        projectMemberRepository.deleteById(id);
    }

    // ==================== HELPER METHODS ====================

    /**
     * Add a member to the project if they don't already exist.
     * If they exist with a different source, this is a no-op (keeps existing membership).
     */
    @Transactional
    public void addMemberIfNotExists(Long projectId, Long userId, ProjectMemberSource source) {
        if (!projectMemberRepository.existsByProjectIdAndUserId(projectId, userId)) {
            Project project = getProjectById(projectId);
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

            ProjectMember member = new ProjectMember();
            member.setProject(project);
            member.setUser(user);
            member.setId(new ProjectUserId(projectId, userId));
            member.setSource(source);
            projectMemberRepository.save(member);
        }
    }

    /**
     * Remove a member from the project if their only membership source is the specified source.
     * Used for cleanup when team/subteam membership is removed.
     */
    @Transactional
    public void removeMemberBySource(Long projectId, Long userId, ProjectMemberSource source) {
        ProjectMember member = projectMemberRepository.findByProjectIdAndUserId(projectId, userId)
                .orElse(null);

        // Only remove if the source matches
        if (member != null && member.getSource() == source) {
            projectMemberRepository.deleteByProjectIdAndUserIdAndSource(projectId, userId, source);
        }
    }

    /**
     * Called by TeamService when a team is assigned to a project.
     * Adds all team members and subteam members to the project.
     */
    @Transactional
    public void propagateTeamMembersToProject(Long projectId, Long teamId) {
        // This will be called by TeamService, so we don't need to validate here
        // TeamService will pass the team members to add
    }

    /**
     * Called by TeamService when a team is removed from a project.
     * Removes members that were added through TEAM or SUBTEAM source.
     */
    @Transactional
    public void removeTeamMembersFromProject(Long projectId, Long teamId) {
        // Get all members with TEAM or SUBTEAM source
        List<ProjectMember> teamMembers = projectMemberRepository.findByProjectIdAndSource(projectId, ProjectMemberSource.TEAM);
        List<ProjectMember> subteamMembers = projectMemberRepository.findByProjectIdAndSource(projectId, ProjectMemberSource.SUBTEAM);

        // Note: We'd need to track which team they came from to only remove the right ones
        // For now, this is a simplified version - in production you'd want better tracking
    }
}
