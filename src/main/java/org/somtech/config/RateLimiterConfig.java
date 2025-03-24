package org.somtech.config;

import com.google.common.cache.CacheBuilder;
import com.google.common.cache.CacheLoader;
import com.google.common.cache.LoadingCache;
import com.google.common.util.concurrent.RateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.somtech.security.service.CacheService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

@Configuration
public class RateLimiterConfig {
    private static final Logger log = LoggerFactory.getLogger(RateLimiterConfig.class);

    @Value("${app.rate-limiter.login}")
    private double loginRateLimiterPermits;

    @Value("${app.rate-limiter.registration}")
    private double registrationRateLimiterPermits;

    @Value("${app.rate-limiter.scan}")
    private double scanRateLimiterPermits;

    @Value("${app.rate-limiter.absence-request}")
    private double absenceRequestRateLimiterPermits;

    @Value("${app.rate-limiter.password-reset}")
    private double passwordResetRateLimiterPermits;

    @Value("${app.rate-limiter.refresh-token}")
    private double refreshTokenRateLimiterPermits;

    // IP-based rate limiting values
    @Value("${app.rate-limiter.ip.max-requests:100}")
    private int ipMaxRequests;

    @Value("${app.rate-limiter.ip.window-minutes:15}")
    private int ipWindowMinutes;

    @Value("${app.rate-limiter.ip.block-minutes:30}")
    private int ipBlockMinutes;

    @Bean(name = "loginRateLimiter")
    public RateLimiter loginRateLimiter() {
        return RateLimiter.create(loginRateLimiterPermits);
    }

    @Bean(name = "registrationRateLimiter")
    public RateLimiter registrationRateLimiter() {
        return RateLimiter.create(registrationRateLimiterPermits);
    }

    @Bean(name = "scanRateLimiter")
    public RateLimiter scanRateLimiter() {
        return RateLimiter.create(scanRateLimiterPermits);
    }

    @Bean(name = "absenceRequestRateLimiter")
    public RateLimiter absenceRequestRateLimiter() {
        return RateLimiter.create(absenceRequestRateLimiterPermits);
    }

    @Bean(name = "passwordResetRequestRateLimiter")
    public RateLimiter passwordResetRateLimiter() {
        return RateLimiter.create(passwordResetRateLimiterPermits, 1, TimeUnit.SECONDS);
    }

    @Bean(name = "refreshTokenRateLimiter")
    public RateLimiter refreshTokenRateLimiter() {
        return RateLimiter.create(refreshTokenRateLimiterPermits);
    }

    /**
     * Cache to track IP request counts within a time window
     */
    @Bean
    public LoadingCache<String, Integer> requestCountsCache() {
        return CacheBuilder.newBuilder()
                .expireAfterWrite(ipWindowMinutes, TimeUnit.MINUTES)
                .build(new CacheLoader<>() {
                    @Override
                    public Integer load(String key) {
                        return 0;
                    }
                });
    }

    /**
     * Cache to track blocked IPs
     */
    @Bean
    public LoadingCache<String, Boolean> blockedIpsCache() {
        return CacheBuilder.newBuilder()
                .expireAfterWrite(ipBlockMinutes, TimeUnit.MINUTES)
                .build(new CacheLoader<>() {
                    @Override
                    public Boolean load(String key) {
                        return false;
                    }
                });
    }

    /**
     * Service to check IP-based rate limiting
     */
    @Bean
    public IpRateLimiterService ipRateLimiterService(
            LoadingCache<String, Integer> requestCountsCache,
            LoadingCache<String, Boolean> blockedIpsCache) {
        return new IpRateLimiterService(requestCountsCache, blockedIpsCache, ipMaxRequests);
    }

    /**
     * Service class to encapsulate IP rate limiting logic
     */
    public static class IpRateLimiterService {
        private final LoadingCache<String, Integer> requestCountsCache;
        private final LoadingCache<String, Boolean> blockedIpsCache;
        private final int maxRequestsPerWindow;

        public IpRateLimiterService(
                LoadingCache<String, Integer> requestCountsCache,
                LoadingCache<String, Boolean> blockedIpsCache,
                int maxRequestsPerWindow) {
            this.requestCountsCache = requestCountsCache;
            this.blockedIpsCache = blockedIpsCache;
            this.maxRequestsPerWindow = maxRequestsPerWindow;
        }

        /**
         * Check if the request from this IP should be allowed
         * @param request the HTTP request
         * @return true if allowed, false if blocked
         * @throws ExecutionException if there's an error with the cache
         */
        public boolean checkRequest(HttpServletRequest request) throws ExecutionException {
            String clientIp = getClientIp(request);

            // Check if IP is blocked
            if (Boolean.TRUE.equals(blockedIpsCache.get(clientIp))) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                        "IP address has been temporarily blocked due to excessive requests");
            }

            // Increment request count
            int requestCount = requestCountsCache.get(clientIp);
            requestCountsCache.put(clientIp, requestCount + 1);

            // Check if requests exceed limit
            if (requestCount >= maxRequestsPerWindow) {
                blockedIpsCache.put(clientIp, true);
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                        "IP address has been temporarily blocked due to excessive requests");
            }

            return true;
        }

        /**
         * Extract client IP from request with comprehensive header checking
         */
        private String getClientIp(HttpServletRequest request) {
            String ipAddress = null;
            StringBuilder logMessage = new StringBuilder("IP resolution: ");

            // Check X-Forwarded-For header
            ipAddress = request.getHeader("X-Forwarded-For");
            logMessage.append("X-Forwarded-For=").append(ipAddress != null ? ipAddress : "null").append(", ");

            if (ipAddress == null || ipAddress.isEmpty() || "unknown".equalsIgnoreCase(ipAddress)) {
                ipAddress = request.getHeader("Proxy-Client-IP");
                logMessage.append("Proxy-Client-IP=").append(ipAddress != null ? ipAddress : "null").append(", ");
            }

            if (ipAddress == null || ipAddress.isEmpty() || "unknown".equalsIgnoreCase(ipAddress)) {
                ipAddress = request.getHeader("WL-Proxy-Client-IP");
                logMessage.append("WL-Proxy-Client-IP=").append(ipAddress != null ? ipAddress : "null").append(", ");
            }

            if (ipAddress == null || ipAddress.isEmpty() || "unknown".equalsIgnoreCase(ipAddress)) {
                ipAddress = request.getHeader("HTTP_X_FORWARDED_FOR");
                logMessage.append("HTTP_X_FORWARDED_FOR=").append(ipAddress != null ? ipAddress : "null").append(", ");
            }

            if (ipAddress == null || ipAddress.isEmpty() || "unknown".equalsIgnoreCase(ipAddress)) {
                ipAddress = request.getHeader("HTTP_CLIENT_IP");
                logMessage.append("HTTP_CLIENT_IP=").append(ipAddress != null ? ipAddress : "null").append(", ");
            }

            if (ipAddress == null || ipAddress.isEmpty() || "unknown".equalsIgnoreCase(ipAddress)) {
                ipAddress = request.getHeader("X-Real-IP");
                logMessage.append("X-Real-IP=").append(ipAddress != null ? ipAddress : "null").append(", ");
            }

            if (ipAddress == null || ipAddress.isEmpty() || "unknown".equalsIgnoreCase(ipAddress)) {
                ipAddress = request.getRemoteAddr();
                logMessage.append("RemoteAddr=").append(ipAddress != null ? ipAddress : "null");
            }

            // In case of multiple proxies, first address is the client
            String originalIp = ipAddress;
            if (ipAddress != null && ipAddress.contains(",")) {
                ipAddress = ipAddress.split(",")[0].trim();
                logMessage.append(", Multiple IPs found: ").append(originalIp).append(" → using first: ").append(ipAddress);
            }

            // Remove IPv6 scope id if present
            if (ipAddress != null && ipAddress.contains("%")) {
                String originalIpv6 = ipAddress;
                ipAddress = ipAddress.split("%")[0];
                logMessage.append(", IPv6 with scope: ").append(originalIpv6).append(" → stripped to: ").append(ipAddress);
            }

            if (ipAddress == null || ipAddress.isEmpty()) {
                log.warn("Could not determine client IP address from request");
                ipAddress = "0.0.0.0"; // Use a placeholder
            } else {
                log.info("{} → Final IP: {}", logMessage, ipAddress);
            }

            return ipAddress;
        }
    }
}