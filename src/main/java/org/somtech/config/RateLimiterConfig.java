package org.somtech.config;

import com.google.common.util.concurrent.RateLimiter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

@Configuration
public class RateLimiterConfig {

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
}