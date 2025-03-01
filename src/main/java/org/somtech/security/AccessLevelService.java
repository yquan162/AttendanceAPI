package org.somtech.security;

import org.somtech.dto.UserAccessLevelDto;
import org.somtech.model.entity.*;
import org.somtech.repository.AccessLevelRepository;
import org.somtech.repository.RoleAccessLevelRepository;
import org.somtech.repository.UserAccessLevelRepository;
import org.somtech.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AccessLevelService {

    private final AccessLevelRepository accessLevelRepository;
    private final RoleAccessLevelRepository roleAccessLevelRepository;
    private final UserAccessLevelRepository userAccessLevelRepository;
    private final UserRepository userRepository;

    @Autowired
    public AccessLevelService(
            AccessLevelRepository accessLevelRepository,
            RoleAccessLevelRepository roleAccessLevelRepository,
            UserAccessLevelRepository userAccessLevelRepository,
            UserRepository userRepository) {
        this.accessLevelRepository = accessLevelRepository;
        this.roleAccessLevelRepository = roleAccessLevelRepository;
        this.userAccessLevelRepository = userAccessLevelRepository;
        this.userRepository = userRepository;
    }

    /**
     * Checks if the current authenticated user has the specified access level or higher
     * Lower level numbers represent higher access (0 is highest)
     *
     * @param level The access level to check for
     * @return true if the user has the specified level or higher
     */
    public boolean hasAccessLevel(int level) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return hasAccessLevel(authentication, level);
    }

    /**
     * Checks if the provided authentication has the specified access level or higher
     *
     * @param authentication The Authentication object
     * @param level The access level to check for (lower = higher access)
     * @return true if the authentication has the specified level or higher
     */
    public boolean hasAccessLevel(Authentication authentication, int level) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return false;
        }

        // Get username from authentication
        String username = authentication.getName();

        // Get user by username
        Optional<User> userOpt = userRepository.findByUsername(username);

        if (userOpt.isEmpty()) {
            return false;
        }

        User user = userOpt.get();

        // Check user-specific access levels first
        if (userAccessLevelRepository.existsByUser_IdAndAccessLevel_Level(user.getId(), level)) {
            return true;
        }

        // Check if user has a higher level (lower number)
        List<UserAccessLevel> userLevels = userAccessLevelRepository.findByUser_Id(user.getId());
        if (userLevels.stream().anyMatch(ual -> ual.getAccessLevel().getLevel() <= level)) {
            return true;
        }

        // If no user-specific level grants access, check role-based access
        Collection<? extends GrantedAuthority> authorities = authentication.getAuthorities();
        Set<String> roles = authorities.stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());

        // Get all access levels assigned to these roles
        List<RoleAccessLevel> roleLevels = roleAccessLevelRepository.findByRoles(roles);

        // Check if any roles have the required access level or lower (lower = higher privilege)
        return roleLevels.stream()
                .anyMatch(roleLevel -> roleLevel.getAccessLevel().getLevel() <= level);
    }

    /**
     * Checks if the current authenticated user has the exact specified access level
     *
     * @param level The exact access level to check for
     * @return true if the user has the exact level
     */
    public boolean hasExactAccessLevel(int level) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()) {
            return false;
        }

        // Get username from authentication
        String username = authentication.getName();

        // Get user by username
        Optional<User> userOpt = userRepository.findByUsername(username);

        if (userOpt.isEmpty()) {
            return false;
        }

        User user = userOpt.get();

        // Check if user has this exact level assigned directly
        if (userAccessLevelRepository.existsByUser_IdAndAccessLevel_Level(user.getId(), level)) {
            return true;
        }

        // Check role-based access
        Collection<? extends GrantedAuthority> authorities = authentication.getAuthorities();
        Set<String> roles = authorities.stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());

        // Get all access levels assigned to these roles
        List<RoleAccessLevel> roleLevels = roleAccessLevelRepository.findByRoles(roles);

        // Check if any roles have the exact required level
        return roleLevels.stream()
                .anyMatch(roleLevel -> roleLevel.getAccessLevel().getLevel() == level);
    }

    /**
     * Get all access levels assigned to a user based on their roles and direct assignments
     */
    public List<Integer> getUserAccessLevels() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()) {
            return Collections.emptyList();
        }

        // Get username from authentication
        String username = authentication.getName();

        // Get user by username
        Optional<User> userOpt = userRepository.findByUsername(username);

        if (userOpt.isEmpty()) {
            return Collections.emptyList();
        }

        User user = userOpt.get();

        // Get directly assigned access levels
        List<Integer> userLevels = userAccessLevelRepository.findByUser_Id(user.getId()).stream()
                .map(ual -> ual.getAccessLevel().getLevel())
                .collect(Collectors.toList());

        // Get role-based access levels
        Collection<? extends GrantedAuthority> authorities = authentication.getAuthorities();
        Set<String> roles = authorities.stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());

        List<Integer> roleLevels = roleAccessLevelRepository.findByRoles(roles).stream()
                .map(roleLevel -> roleLevel.getAccessLevel().getLevel())
                .collect(Collectors.toList());

        // Combine both lists and remove duplicates
        Set<Integer> allLevels = new HashSet<>();
        allLevels.addAll(userLevels);
        allLevels.addAll(roleLevels);

        return allLevels.stream()
                .sorted()
                .collect(Collectors.toList());
    }

    /**
     * Get all access levels in the system
     */
    public List<AccessLevel> getAllAccessLevels() {
        return accessLevelRepository.findAllByOrderByLevelAsc();
    }

    /**
     * Assign an access level to a role
     */
    @Transactional
    public void assignAccessLevelToRole(String role, int level) {
        // Ensure role is prefixed with ROLE_ if needed
        if (!role.startsWith("ROLE_")) {
            role = "ROLE_" + role;
        }

        // Check if the assignment already exists
        if (roleAccessLevelRepository.existsByRoleAndAccessLevel_Level(role, level)) {
            return; // Already assigned
        }

        AccessLevel accessLevel = accessLevelRepository.findByLevel(level)
                .orElseThrow(() -> new IllegalArgumentException("Access level not found: " + level));

        RoleAccessLevel roleAccessLevel = new RoleAccessLevel();
        roleAccessLevel.setRole(role);
        roleAccessLevel.setAccessLevel(accessLevel);

        roleAccessLevelRepository.save(roleAccessLevel);
    }

    /**
     * Remove an access level from a role
     */
    @Transactional
    public void removeAccessLevelFromRole(String role, int level) {
        // Ensure role is prefixed with ROLE_ if needed
        if (!role.startsWith("ROLE_")) {
            role = "ROLE_" + role;
        }

        roleAccessLevelRepository.deleteByRoleAndAccessLevel_Level(role, level);
    }

    /**
     * Get all access levels assigned to a role
     */
    public List<AccessLevel> getRoleAccessLevels(String role) {
        // Ensure role is prefixed with ROLE_ if needed
        if (!role.startsWith("ROLE_")) {
            role = "ROLE_" + role;
        }

        return roleAccessLevelRepository.findByRole(role).stream()
                .map(RoleAccessLevel::getAccessLevel)
                .sorted((a1, a2) -> Integer.compare(a1.getLevel(), a2.getLevel()))
                .collect(Collectors.toList());
    }

    /**
     * Assign an access level directly to a user
     */
    @Transactional
    public UserAccessLevelDto assignAccessLevelToUser(Long userId, int level, String adminUsername) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        AccessLevel accessLevel = accessLevelRepository.findByLevel(level)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Access level not found"));

        User admin = userRepository.findByUsername(adminUsername)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Admin user not found"));

        // Check if assignment already exists
        if (userAccessLevelRepository.existsByUser_IdAndAccessLevel_Level(userId, level)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "User already has this access level");
        }

        UserAccessLevel userAccessLevel = new UserAccessLevel();
        userAccessLevel.setUser(user);
        userAccessLevel.setAccessLevel(accessLevel);
        userAccessLevel.setGrantedBy(admin);
        userAccessLevel.setGrantedAt(LocalDateTime.now());

        UserAccessLevel saved = userAccessLevelRepository.save(userAccessLevel);

        return convertToDTO(saved);
    }

    /**
     * Remove an access level from a user
     */
    @Transactional
    public void removeAccessLevelFromUser(Long userId, int level) {
        // Check if user and level exist
        if (!userRepository.existsById(userId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
        }

        if (!accessLevelRepository.findByLevel(level).isPresent()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Access level not found");
        }

        // Check if assignment exists
        if (!userAccessLevelRepository.existsByUser_IdAndAccessLevel_Level(userId, level)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User does not have this access level");
        }

        userAccessLevelRepository.deleteByUser_IdAndAccessLevel_Level(userId, level);
    }

    /**
     * Get all access levels assigned to a user
     */
    public List<UserAccessLevelDto> getUserDirectAccessLevels(Long userId) {
        // Check if user exists
        if (!userRepository.existsById(userId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
        }

        List<UserAccessLevel> userLevels = userAccessLevelRepository.findByUser_Id(userId);

        return userLevels.stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * Get all users who have been directly assigned a specific access level
     */
    public List<UserAccessLevelDto> getUsersWithAccessLevel(int level) {
        // Check if level exists
        if (!accessLevelRepository.findByLevel(level).isPresent()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Access level not found");
        }

        List<UserAccessLevel> userLevels = userAccessLevelRepository.findByAccessLevel_Level(level);

        return userLevels.stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * Helper method to convert entity to DTO
     */
    private UserAccessLevelDto convertToDTO(UserAccessLevel userAccessLevel) {
        UserAccessLevelDto dto = new UserAccessLevelDto();

        dto.setUserId(userAccessLevel.getUser().getId());
        dto.setUsername(userAccessLevel.getUser().getUsername());
        dto.setRealName(userAccessLevel.getUser().getRealName());
        dto.setEmail(userAccessLevel.getUser().getEmail());

        dto.setLevel(userAccessLevel.getAccessLevel().getLevel());
        dto.setLevelName(userAccessLevel.getAccessLevel().getName());

        dto.setGrantedBy(userAccessLevel.getGrantedBy().getUsername());
        dto.setGrantedAt(userAccessLevel.getGrantedAt());

        return dto;
    }
}