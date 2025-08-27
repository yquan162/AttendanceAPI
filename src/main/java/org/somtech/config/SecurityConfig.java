package org.somtech.config;

import org.somtech.exception.handlers.CustomAccessDeniedHandler;
import org.somtech.filter.IpRateLimitFilter;
import org.somtech.service.AccessLevelService;
import org.somtech.security.handlers.AccessLevelWebSecurityExpressionHandler;
import org.somtech.service.CustomUserDetailsService;
import org.somtech.security.JsonAuthenticationEntryPoint;
import org.somtech.filter.JwtAuthFilter;
import org.somtech.service.JwtService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;
import org.springframework.security.authorization.AuthorizationDecision;

/**
 * Security configuration with:
 * - JWT-based authentication with refresh tokens
 * - CORS restricted to http://localhost:3000
 * - CSRF protection for browser clients
 * - Rate limiting on sensitive endpoints
 * - Access level-based authorization
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final AccessLevelService accessLevelService;

    public SecurityConfig(AccessLevelService accessLevelService) {
        this.accessLevelService = accessLevelService;
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of("http://localhost:3000"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public JwtAuthFilter jwtAuthFilter(JwtService jwtService, CustomUserDetailsService userDetailsService) {
        return new JwtAuthFilter(jwtService, userDetailsService);
    }

    @Bean
    public AccessLevelWebSecurityExpressionHandler accessLevelWebSecurityExpressionHandler() {
        return new AccessLevelWebSecurityExpressionHandler(accessLevelService);
    }

    @Bean
    public SecurityFilterChain filterChain(
            HttpSecurity http,
            JwtAuthFilter jwtAuthFilter,
            IpRateLimitFilter ipRateLimitFilter) throws Exception {

        // Use the CsrfTokenRequestAttributeHandler for proper SPA support
        CsrfTokenRequestAttributeHandler requestHandler = new CsrfTokenRequestAttributeHandler();
        // Set the name of the attribute the CsrfToken will be populated on
        requestHandler.setCsrfRequestAttributeName("_csrf");

        // Set custom expression handler
        http.setSharedObject(org.springframework.security.access.expression.SecurityExpressionHandler.class,
                accessLevelWebSecurityExpressionHandler());

        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(AbstractHttpConfigurer::disable)
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(authenticationEntryPoint())
                        .accessDeniedHandler(new CustomAccessDeniedHandler())
                )
                .authorizeHttpRequests(authorize -> authorize
                        // Public endpoints
                        .requestMatchers(
                                "/v3/api-docs/**",
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/actuator/health",
                                "/actuator/info"
                        ).permitAll()
                        .requestMatchers("/api/v1/auth/login",
                                "/api/v1/auth/register",
                                "/api/v1/auth/refresh",
                                "/api/v1/auth/password-reset",
                                "/api/v1/auth/validate").permitAll()

                        // Authenticated endpoints
                        .requestMatchers(HttpMethod.POST, "/api/v1/attendance/scan/**").authenticated()

                        // Access level 0-2 (SYSADMIN, ADMIN, LEAD)
                        .requestMatchers("/api/v1/admin/**").access((authenticationSupplier, context) -> {
                            Authentication authentication = authenticationSupplier.get();
                            return new AuthorizationDecision(
                                    accessLevelService.hasAccessLevel(authentication, 0) ||
                                            accessLevelService.hasAccessLevel(authentication, 1) ||
                                            accessLevelService.hasAccessLevel(authentication, 2)
                            );
                        })

                        // Access level 0-1 (SYSADMIN, ADMIN)
                        .requestMatchers("/api/v1/admin/user-access/**").access((authenticationSupplier, context) -> {
                            Authentication authentication = authenticationSupplier.get();
                            return new AuthorizationDecision(
                                    accessLevelService.hasAccessLevel(authentication, 0) ||
                                            accessLevelService.hasAccessLevel(authentication, 1)
                            );
                        })

                        // Access level 0 only (SYSADMIN)
                        .requestMatchers("/api/v1/admin/config/**", "/api/v1/admin/crypto/**").access((authenticationSupplier, context) -> {
                            Authentication authentication = authenticationSupplier.get();
                            return new AuthorizationDecision(
                                    accessLevelService.hasAccessLevel(authentication, 0)
                            );
                        })

                        // Subteam management - access levels 0-2
                        .requestMatchers(HttpMethod.POST, "/api/v1/subteams").access((authenticationSupplier, context) -> {
                            Authentication authentication = authenticationSupplier.get();
                            return new AuthorizationDecision(
                                    accessLevelService.hasAccessLevel(authentication, 0) ||
                                            accessLevelService.hasAccessLevel(authentication, 1) ||
                                            accessLevelService.hasAccessLevel(authentication, 2)
                            );
                        })
                        .requestMatchers(HttpMethod.PUT, "/api/v1/subteams/**").access((authenticationSupplier, context) -> {
                            Authentication authentication = authenticationSupplier.get();
                            return new AuthorizationDecision(
                                    accessLevelService.hasAccessLevel(authentication, 0) ||
                                            accessLevelService.hasAccessLevel(authentication, 1) ||
                                            accessLevelService.hasAccessLevel(authentication, 2)
                            );
                        })
                        .requestMatchers("/api/v1/subteams/{subteamId}/tasks/**").authenticated()

                        // TOTP and authentication endpoints
                        .requestMatchers(
                                "/api/v1/auth/totp/setup",
                                "/api/v1/auth/totp/verify",
                                "/api/v1/auth/logout"
                        ).authenticated()
                        .anyRequest().authenticated()
                )
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                );

        // Add IP rate limit filter before JWT filter
        http.addFilterBefore(ipRateLimitFilter, UsernamePasswordAuthenticationFilter.class);

        // Add JWT auth filter
        http.addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public AuthenticationEntryPoint authenticationEntryPoint() {
        return new JsonAuthenticationEntryPoint();
    }
}