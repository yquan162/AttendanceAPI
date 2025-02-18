package org.somtech.security;

import com.google.common.util.concurrent.RateLimiter;
import org.somtech.model.entity.User;
import org.somtech.repository.UserRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.TimeUnit;

@Service
public class PasswordResetService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TotpService totpService;
    private final RateLimiter passwordResetRateLimiter;
    private static final Logger logger = LoggerFactory.getLogger(PasswordResetService.class);

    public PasswordResetService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            TotpService totpService,
            @Qualifier("passwordResetRequestRateLimiter") RateLimiter passwordResetRateLimiter
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.totpService = totpService;
        this.passwordResetRateLimiter = passwordResetRateLimiter;
    }

    @Transactional
    public void resetPasswordWithTotp(String username, String totpCode, String newPassword) {
        if (!passwordResetRateLimiter.tryAcquire(1, 100, TimeUnit.MILLISECONDS)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
        }

        userRepository.findByUsername(username)
                .ifPresentOrElse(user -> processValidUser(user, totpCode, newPassword),
                        () -> simulateProcessing());
    }

    private void processValidUser(User user, String totpCode, String newPassword) {
        try {
            if(user.getRole().equals("ROLE_SYSADMIN") || user.getId() == 2){
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot modify foundational accounts");
            }
            logger.info("Attempting password reset for: {}", user.getUsername());
            logger.debug("TOTP Secret: {}, Enabled: {}", user.getTotpSecret(), user.isTotpEnabled());

            if (user.getTotpSecret() == null || !user.isTotpEnabled()) {
                logger.error("TOTP not configured for user: {}", user.getUsername());
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "TOTP not enabled");
            }

            logger.debug("Validating code: {} against secret: {}", totpCode, user.getTotpSecret());
            boolean valid = totpService.validateCode(user.getTotpSecret(), totpCode);

            if (!valid) {
                logger.error("Invalid TOTP code for user: {}", user.getUsername());
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid TOTP code");
            }

            logger.info("Updating password for user: {}", user.getUsername());
            user.setPassword(passwordEncoder.encode(newPassword));
            userRepository.save(user);

        }
        catch(ResponseStatusException rse){
            logger.error("Password reset failed for user: {}", user.getUsername(), rse);
            simulateProcessing();
            throw rse;
        }
        catch (Exception e) {
            logger.error("Password reset failed for user: {}", user.getUsername(), e);
            simulateProcessing();
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Internal Server Error");
        }
    }

    private void simulateProcessing() {
        // Simulate TOTP validation to prevent timing attacks
        try {
            TimeUnit.MILLISECONDS.sleep(1500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}