package org.somtech.security;

import org.somtech.security.service.AccessLevelService;
import org.springframework.security.access.expression.SecurityExpressionRoot;
import org.springframework.security.access.expression.method.MethodSecurityExpressionOperations;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * Custom security expression root that adds methods for access level checks
 */
public class AccessLevelSecurityExpressionRoot extends SecurityExpressionRoot implements MethodSecurityExpressionOperations {

    private final AccessLevelService accessLevelService;
    private Object filterObject;
    private Object returnObject;
    private Object target;

    public AccessLevelSecurityExpressionRoot(Authentication authentication, AccessLevelService accessLevelService) {
        super(authentication);
        this.accessLevelService = accessLevelService;
    }

    /**
     * Check if the authenticated user has the specified access level or higher
     * (Lower numbers represent higher access, e.g., 0 is highest)
     */
    public boolean hasAccessLevel(int level) {
        return accessLevelService.hasAccessLevel(this.getAuthentication(), level);
    }

    /**
     * Check if the authenticated user has any of the specified access levels
     */
    public boolean hasAnyAccessLevel(int... levels) {
        for (int level : levels) {
            if (accessLevelService.hasAccessLevel(this.getAuthentication(), level)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Check if the authenticated user has all of the specified access levels
     */
    public boolean hasAllAccessLevels(int... levels) {
        for (int level : levels) {
            if (!accessLevelService.hasAccessLevel(this.getAuthentication(), level)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Check if the authenticated user has the exact specified access level
     */
    public boolean hasExactAccessLevel(int level) {
        return accessLevelService.hasExactAccessLevel(level);
    }

    /**
     * Get the roles of the authenticated user as a set of strings
     */
    public Set<String> roles() {
        return getAuthentication().getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());
    }

    @Override
    public void setFilterObject(Object filterObject) {
        this.filterObject = filterObject;
    }

    @Override
    public Object getFilterObject() {
        return this.filterObject;
    }

    @Override
    public void setReturnObject(Object returnObject) {
        this.returnObject = returnObject;
    }

    @Override
    public Object getReturnObject() {
        return this.returnObject;
    }

    @Override
    public Object getThis() {
        return target;
    }

    public void setThis(Object target) {
        this.target = target;
    }
}