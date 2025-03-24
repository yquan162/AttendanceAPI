package org.somtech.security.handlers;

import jakarta.servlet.http.HttpServletRequest;
import org.somtech.security.service.AccessLevelService;
import org.springframework.security.access.expression.SecurityExpressionRoot;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.FilterInvocation;
import org.springframework.security.web.access.expression.DefaultWebSecurityExpressionHandler;
import org.springframework.security.web.access.expression.WebSecurityExpressionRoot;

/**
 * Custom Web Security Expression Handler that adds access level expressions
 * for use in HTTP security configuration
 */
public class AccessLevelWebSecurityExpressionHandler extends DefaultWebSecurityExpressionHandler {

    private final AccessLevelService accessLevelService;

    public AccessLevelWebSecurityExpressionHandler(AccessLevelService accessLevelService) {
        this.accessLevelService = accessLevelService;
    }

    @Override
    protected SecurityExpressionRoot createSecurityExpressionRoot(
            Authentication authentication, FilterInvocation fi) {

        HttpServletRequest request = fi.getRequest();
        AccessLevelWebSecurityExpressionRoot root =
                new AccessLevelWebSecurityExpressionRoot(authentication, fi, accessLevelService);

        root.setPermissionEvaluator(getPermissionEvaluator());
        root.setRoleHierarchy(getRoleHierarchy());

        // Use the default role prefix "ROLE_"
        root.setDefaultRolePrefix("ROLE_");

        return root;
    }

    /**
     * Custom Security Expression Root for web requests
     */
    private static class AccessLevelWebSecurityExpressionRoot extends WebSecurityExpressionRoot {
        private final AccessLevelService accessLevelService;

        public AccessLevelWebSecurityExpressionRoot(
                Authentication authentication,
                FilterInvocation filterInvocation,
                AccessLevelService accessLevelService) {
            super(authentication, filterInvocation);
            this.accessLevelService = accessLevelService;
        }

        /**
         * Check if the authenticated user has the specified access level or higher
         */
        public boolean hasAccessLevel(int level) {
            return accessLevelService.hasAccessLevel(getAuthentication(), level);
        }

        /**
         * Check if the authenticated user has any of the specified access levels
         */
        public boolean hasAnyAccessLevel(int... levels) {
            for (int level : levels) {
                if (accessLevelService.hasAccessLevel(getAuthentication(), level)) {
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
                if (!accessLevelService.hasAccessLevel(getAuthentication(), level)) {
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
    }
}