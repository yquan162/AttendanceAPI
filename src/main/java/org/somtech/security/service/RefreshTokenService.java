package org.somtech.security.service;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.somtech.model.entity.RefreshToken;
import org.somtech.model.entity.User;
import org.somtech.repository.RefreshTokenRepository;
import org.somtech.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;

@Service
public class RefreshTokenService {
    private static final Logger logger = LoggerFactory.getLogger(RefreshTokenService.class);
    private static final SecureRandom secureRandom = new SecureRandom();
    private static final Base64.Encoder base64Encoder = Base64.getUrlEncoder();

    @Value("${jwt.refresh.expiration:7}") // Default to 7 days if not specified
    private long refreshTokenExpirationDays;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private UserRepository userRepository;

    /**
     * Creates a new refresh token for the given user
     */
    @Transactional
    public RefreshToken createRefreshToken(String username, String ipAddress) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUser(user);
        refreshToken.setToken(generateTokenString());

        // Debug logging for expiryDate
        Instant expiryDate = Instant.now().plusSeconds(refreshTokenExpirationDays * 24 * 60 * 60);
        logger.info("Setting token expiry date to: {}", expiryDate);
        refreshToken.setExpiryDate(expiryDate);

        // Debug logging for other fields
        Instant now = Instant.now();
        logger.info("Setting token issuedAt to: {}", now);
        refreshToken.setIssuedAt(now);

        logger.info("Setting token issuedByIp to: {}", ipAddress);
        refreshToken.setIssuedByIp(ipAddress);

        refreshToken.setActive(true);

        // Log the token object before saving
        logger.info("Saving token with expiryDate={}, issuedAt={}, isActive={}",
                refreshToken.getExpiryDate(),
                refreshToken.getIssuedAt(),
                refreshToken.isActive());

        return refreshTokenRepository.save(refreshToken);
    }

    /**
     * Validates a refresh token and returns the associated username if valid
     */
    @Transactional
    public String validateRefreshToken(String token, String ipAddress) {
        RefreshToken refreshToken = refreshTokenRepository.findByToken(token)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token"));

        if (!refreshToken.isValid()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token is expired or revoked");
        }

        // Generate a new refresh token to replace the current one (token rotation)
        RefreshToken newRefreshToken = new RefreshToken();
        newRefreshToken.setUser(refreshToken.getUser());
        newRefreshToken.setToken(generateTokenString());
        newRefreshToken.setExpiryDate(Instant.now().plusSeconds(refreshTokenExpirationDays * 24 * 60 * 60));
        newRefreshToken.setIssuedAt(Instant.now());
        newRefreshToken.setIssuedByIp(ipAddress);
        newRefreshToken.setActive(true);
        refreshTokenRepository.save(newRefreshToken);

        // Revoke the current refresh token
        refreshToken.setRevokedAt(Instant.now());
        refreshToken.setRevokedByIp(ipAddress);
        refreshToken.setReplacedByToken(newRefreshToken.getToken());
        refreshToken.setActive(false);
        refreshTokenRepository.save(refreshToken);

        return refreshToken.getUser().getUsername();
    }

    /**
     * Revokes a specific refresh token
     */
    @Transactional
    public void revokeRefreshToken(String token, String ipAddress) {
        RefreshToken refreshToken = refreshTokenRepository.findByToken(token)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Refresh token not found"));

        refreshToken.setRevokedAt(Instant.now());
        refreshToken.setRevokedByIp(ipAddress);
        refreshToken.setActive(false);
        refreshTokenRepository.save(refreshToken);
    }

    /**
     * Revokes all refresh tokens for a user
     */
    @Transactional
    public void revokeAllUserTokens(Long userId, String ipAddress) {
        refreshTokenRepository.revokeAllUserTokens(userId, Instant.now(), ipAddress);
    }

    /**
     * Scheduled job to clean up expired tokens
     */
    @Scheduled(cron = "0 0 * * * *") // Run once an hour
    @Transactional
    public void cleanupExpiredTokens() {
        // Deactivate expired tokens
        int deactivated = refreshTokenRepository.deactivateExpiredTokens(Instant.now());

        // Delete tokens that are more than 7 days expired
        int deleted = refreshTokenRepository.deleteOldTokens(Instant.now().minusSeconds(7 * 24 * 60 * 60));

        logger.info("Cleanup job: {} tokens deactivated, {} tokens deleted", deactivated, deleted);
    }

    /**
     * Generate a secure random token
     */
    private String generateTokenString() {
        byte[] randomBytes = new byte[64];
        secureRandom.nextBytes(randomBytes);
        return base64Encoder.encodeToString(randomBytes);
    }

    /**
     * Helper method to extract IP address from the request
     */
    public String getClientIp(HttpServletRequest request) {
        String ipAddress = null;
        StringBuilder logMessage = new StringBuilder("Token IP resolution: ");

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
            logger.warn("Could not determine client IP address for token operation");
            ipAddress = "0.0.0.0"; // Use a placeholder
        } else {
            logger.info("{} → Final token IP: {}", logMessage, ipAddress);
        }

        return ipAddress;
    }
}