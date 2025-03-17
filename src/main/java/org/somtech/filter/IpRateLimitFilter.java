package org.somtech.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.somtech.config.RateLimiterConfig.IpRateLimiterService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutionException;

/**
 * Filter to apply IP-based rate limiting to all requests
 * Runs before other filters in the chain
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class IpRateLimitFilter extends OncePerRequestFilter {

    private static final Logger logger = LoggerFactory.getLogger(IpRateLimitFilter.class);

    private final IpRateLimiterService ipRateLimiterService;
    private final ObjectMapper objectMapper;

    @Autowired
    public IpRateLimitFilter(IpRateLimiterService ipRateLimiterService, ObjectMapper objectMapper) {
        this.ipRateLimiterService = ipRateLimiterService;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        // Skip rate limiting for certain paths like static resources or health checks
        String path = request.getRequestURI();
        if (shouldSkipRateLimit(path)) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            // Check if request is allowed by IP rate limiter
            ipRateLimiterService.checkRequest(request);

            // Continue with the request if allowed
            filterChain.doFilter(request, response);

        } catch (ResponseStatusException e) {
            logger.warn("Rate limit exceeded for IP: {}, path: {}",
                    request.getRemoteAddr(), request.getRequestURI());

            // Return rate limit error response
            response.setStatus(e.getStatusCode().value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);

            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("timestamp", Instant.now().toString());
            errorResponse.put("status", HttpStatus.TOO_MANY_REQUESTS.value());
            errorResponse.put("error", "Too Many Requests");
            errorResponse.put("message", e.getReason());
            errorResponse.put("path", request.getRequestURI());

            response.getWriter().write(objectMapper.writeValueAsString(errorResponse));
        } catch (ExecutionException e) {
            logger.error("Error checking rate limit", e);
            filterChain.doFilter(request, response);
        }
    }

    /**
     * Determine if rate limiting should be skipped for certain paths
     */
    private boolean shouldSkipRateLimit(String path) {
        // Skip rate limiting for Swagger/OpenAPI docs
        if (path.startsWith("/v3/api-docs") ||
                path.startsWith("/swagger-ui") ||
                path.startsWith("/swagger-resources")) {
            return true;
        }

        // Skip for health checks and static resources
        if (path.equals("/actuator/health") ||
                path.startsWith("/actuator/info") ||
                path.contains(".") || // Skip files with extensions like .js, .css, etc.
                path.equals("/error")) {
            return true;
        }

        return false;
    }
}