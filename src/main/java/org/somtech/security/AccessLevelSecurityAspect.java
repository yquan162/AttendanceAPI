package org.somtech.security;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.somtech.security.service.AccessLevelService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import java.util.Arrays;

@Aspect
@Component
public class AccessLevelSecurityAspect {

    private final AccessLevelService accessLevelService;

    @Autowired
    public AccessLevelSecurityAspect(AccessLevelService accessLevelService) {
        this.accessLevelService = accessLevelService;
    }

    @Around("@annotation(requiresAccessLevel)")
    public Object checkAccessLevel(ProceedingJoinPoint joinPoint, RequiresAccessLevel requiresAccessLevel) throws Throwable {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()) {
            throw new AccessDeniedException("Authentication required");
        }

        int[] requiredLevels = requiresAccessLevel.value();
        boolean allLevelsRequired = requiresAccessLevel.allLevels();
        boolean exactLevelRequired = requiresAccessLevel.exactLevel();

        boolean hasAccess;

        if (exactLevelRequired) {
            if (allLevelsRequired) {
                hasAccess = Arrays.stream(requiredLevels)
                        .allMatch(level -> accessLevelService.hasExactAccessLevel(level));
            } else {
                hasAccess = Arrays.stream(requiredLevels)
                        .anyMatch(level -> accessLevelService.hasExactAccessLevel(level));
            }
        } else {
            if (allLevelsRequired) {
                hasAccess = Arrays.stream(requiredLevels)
                        .allMatch(level -> accessLevelService.hasAccessLevel(authentication, level));
            } else {
                hasAccess = Arrays.stream(requiredLevels)
                        .anyMatch(level -> accessLevelService.hasAccessLevel(authentication, level));
            }
        }

        if (!hasAccess) {
            throw new AccessDeniedException("Insufficient access level");
        }

        return joinPoint.proceed();
    }
}