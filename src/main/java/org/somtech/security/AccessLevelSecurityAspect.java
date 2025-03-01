package org.somtech.security;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.somtech.model.entity.User;
import org.somtech.model.entity.UserAccessLevel;
import org.somtech.repository.RoleAccessLevelRepository;
import org.somtech.repository.UserAccessLevelRepository;
import org.somtech.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Aspect
@Component
public class AccessLevelSecurityAspect {

    private final RoleAccessLevelRepository roleAccessLevelRepository;
    private final UserAccessLevelRepository userAccessLevelRepository;
    private final UserRepository userRepository;

    @Autowired
    public AccessLevelSecurityAspect(
            RoleAccessLevelRepository roleAccessLevelRepository,
            UserAccessLevelRepository userAccessLevelRepository,
            UserRepository userRepository) {
        this.roleAccessLevelRepository = roleAccessLevelRepository;
        this.userAccessLevelRepository = userAccessLevelRepository;
        this.userRepository = userRepository;
    }

    @Around("@annotation(requiresAccessLevel)")
    public Object checkAccessLevel(ProceedingJoinPoint joinPoint, RequiresAccessLevel requiresAccessLevel) throws Throwable {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()) {
            throw new AccessDeniedException("Authentication required");
        }

        String username = authentication.getName();
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new AccessDeniedException("User not found"));

        // Get user's direct access levels
        List<UserAccessLevel> userAccessLevels = userAccessLevelRepository.findByUser_Id(user.getId());
        Set<Integer> userDirectLevels = userAccessLevels.stream()
                .map(ual -> ual.getAccessLevel().getLevel())
                .collect(Collectors.toSet());

        // Get user's role-based access levels
        Collection<? extends GrantedAuthority> authorities = authentication.getAuthorities();
        Set<String> roles = authorities.stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());

        // Get required access levels
        int[] requiredLevels = requiresAccessLevel.value();
        boolean allLevelsRequired = requiresAccessLevel.allLevels();
        boolean exactLevelRequired = requiresAccessLevel.exactLevel();

        // Check if user has required access levels
        boolean hasAccess;

        if (exactLevelRequired) {
            // For exact level matching, check both direct user levels and role-based levels
            if (allLevelsRequired) {
                // Must have ALL exact levels specified
                hasAccess = Arrays.stream(requiredLevels)
                        .allMatch(level -> hasExactLevel(level, userDirectLevels, roles));
            } else {
                // Must have ANY exact level specified
                hasAccess = Arrays.stream(requiredLevels)
                        .anyMatch(level -> hasExactLevel(level, userDirectLevels, roles));
            }
        } else {
            // For "equal or higher" level matching
            if (allLevelsRequired) {
                // Must satisfy ALL required level checks
                hasAccess = Arrays.stream(requiredLevels)
                        .allMatch(level -> hasEqualOrHigherLevel(level, userDirectLevels, roles));
            } else {
                // Must satisfy ANY required level check
                hasAccess = Arrays.stream(requiredLevels)
                        .anyMatch(level -> hasEqualOrHigherLevel(level, userDirectLevels, roles));
            }
        }

        if (!hasAccess) {
            throw new AccessDeniedException("Insufficient access level");
        }

        // Allow the method to proceed
        return joinPoint.proceed();
    }

    /**
     * Check if user has the exact access level, either directly assigned or through a role
     */
    private boolean hasExactLevel(int level, Set<Integer> userDirectLevels, Set<String> roles) {
        // Check direct user levels first
        if (userDirectLevels.contains(level)) {
            return true;
        }

        // Then check role-based levels
        return roleAccessLevelRepository.findByRoles(roles).stream()
                .anyMatch(ral -> ral.getAccessLevel().getLevel() == level);
    }

    /**
     * Check if user has the specified level or higher access (lower number),
     * either directly assigned or through a role
     */
    private boolean hasEqualOrHigherLevel(int level, Set<Integer> userDirectLevels, Set<String> roles) {
        // Check direct user levels first
        if (userDirectLevels.stream().anyMatch(userLevel -> userLevel <= level)) {
            return true;
        }

        // Then check role-based levels
        return roleAccessLevelRepository.findByRoles(roles).stream()
                .anyMatch(ral -> ral.getAccessLevel().getLevel() <= level);
    }
}