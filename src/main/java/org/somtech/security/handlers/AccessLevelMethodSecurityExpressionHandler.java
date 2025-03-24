package org.somtech.security.handlers;

import org.aopalliance.intercept.MethodInvocation;
import org.somtech.security.AccessLevelSecurityExpressionRoot;
import org.somtech.security.service.AccessLevelService;
import org.springframework.security.access.expression.method.DefaultMethodSecurityExpressionHandler;
import org.springframework.security.access.expression.method.MethodSecurityExpressionOperations;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.core.Authentication;

/**
 * Custom security expression handler that uses our AccessLevelSecurityExpressionRoot
 */
public class AccessLevelMethodSecurityExpressionHandler extends DefaultMethodSecurityExpressionHandler {

    private final AuthenticationTrustResolver trustResolver = new AuthenticationTrustResolverImpl();
    private final AccessLevelService accessLevelService;

    public AccessLevelMethodSecurityExpressionHandler(AccessLevelService accessLevelService) {
        this.accessLevelService = accessLevelService;
    }

    @Override
    protected MethodSecurityExpressionOperations createSecurityExpressionRoot(
            Authentication authentication, MethodInvocation invocation) {

        AccessLevelSecurityExpressionRoot root =
                new AccessLevelSecurityExpressionRoot(authentication, accessLevelService);
        root.setPermissionEvaluator(getPermissionEvaluator());
        root.setTrustResolver(trustResolver);
        root.setRoleHierarchy(getRoleHierarchy());
        root.setDefaultRolePrefix(getDefaultRolePrefix());

        return root;
    }
}