package org.somtech.config;

import org.somtech.exception.CustomAccessDeniedHandler;
import org.somtech.filter.CsrfTokenResponseHeaderFilter;
import org.somtech.filter.IpRateLimitFilter;
import org.somtech.security.CustomUserDetailsService;
import org.somtech.security.JsonAuthenticationEntryPoint;
import org.somtech.security.JwtAuthFilter;
import org.somtech.security.JwtService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;


/**
 * Security configuration with:
 * - JWT-based authentication with refresh tokens
 * - CORS restricted to http://localhost:3000
 * - CSRF protection for browser clients
 * - Rate limiting on sensitive endpoints
 * - Role-based access control:
 *   - SYSADMIN: Full access
 *   - ADMIN: User management + meeting control
 *   - USER: Basic attendance tracking
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public CsrfTokenResponseHeaderFilter csrfTokenResponseHeaderFilter() {
        return new CsrfTokenResponseHeaderFilter();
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
    public SecurityFilterChain filterChain(
            HttpSecurity http,
            JwtAuthFilter jwtAuthFilter,
            IpRateLimitFilter ipRateLimitFilter) throws Exception {

        // Use the CsrfTokenRequestAttributeHandler for proper SPA support
        CsrfTokenRequestAttributeHandler requestHandler = new CsrfTokenRequestAttributeHandler();
        // Set the name of the attribute the CsrfToken will be populated on
        requestHandler.setCsrfRequestAttributeName("_csrf");

        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(csrf -> csrf
                        .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                        .csrfTokenRequestHandler(requestHandler)
                        // Disable CSRF for these API endpoints (typically non-browser clients)
                        .ignoringRequestMatchers(
                                "/api/auth/login",
                                "/api/auth/refresh",
                                "/api/auth/register",
                                "/api/attendance/scan/**"
                        )
                )
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(authenticationEntryPoint())
                        .accessDeniedHandler(new CustomAccessDeniedHandler())
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/v3/api-docs/**",
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/actuator/health",
                                "/actuator/info"
                        ).permitAll()
                        .requestMatchers("/api/auth/login", "/api/auth/register", "/api/auth/refresh", "/api/auth/password-reset").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/attendance/scan/**").authenticated()
                        // Admin endpoints accessible to both ADMIN and SYSADMIN
                        .requestMatchers(HttpMethod.PUT, "/api/admin/users/**").hasAnyRole("ADMIN", "SYSADMIN")
                        .requestMatchers("/api/admin/config/**").hasAnyRole("ADMIN", "SYSADMIN")
                        .requestMatchers("/api/admin/**").hasAnyRole("ADMIN", "SYSADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/subteams").hasAnyRole("ADMIN", "SYSADMIN", "LEAD")
                        .requestMatchers(HttpMethod.PUT, "/api/subteams/**").hasAnyRole("ADMIN", "SYSADMIN", "LEAD")
                        .requestMatchers("/api/subteams/{subteamId}/tasks/**").authenticated()
                        .requestMatchers(
                                "/api/auth/totp/setup",
                                "/api/auth/totp/verify",
                                "/api/auth/logout"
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

        // Add CSRF token header filter
        http.addFilterAfter(csrfTokenResponseHeaderFilter(), JwtAuthFilter.class);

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