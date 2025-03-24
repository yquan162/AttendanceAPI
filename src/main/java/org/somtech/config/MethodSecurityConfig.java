package org.somtech.config;

import org.somtech.security.handlers.AccessLevelMethodSecurityExpressionHandler;
import org.somtech.security.service.AccessLevelService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.expression.method.MethodSecurityExpressionHandler;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

/**
 * Configuration for method-level security with our custom access level expressions
 */
@Configuration
@EnableMethodSecurity
public class MethodSecurityConfig {

    private final AccessLevelService accessLevelService;

    @Autowired
    public MethodSecurityConfig(AccessLevelService accessLevelService) {
        this.accessLevelService = accessLevelService;
    }

    @Bean
    public MethodSecurityExpressionHandler methodSecurityExpressionHandler() {
        return new AccessLevelMethodSecurityExpressionHandler(accessLevelService);
    }
}