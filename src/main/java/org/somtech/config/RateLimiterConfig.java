package org.somtech.config;

import com.google.common.util.concurrent.RateLimiter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RateLimiterConfig {
    @Bean(name = "loginRateLimiter")
    public RateLimiter loginRateLimiter() {
        return RateLimiter.create(5); // 5 permits/second
    }

    @Bean(name = "registrationRateLimiter")
    public RateLimiter registrationRateLimiter() {
        return RateLimiter.create(2); // 2 permits/second
    }

    @Bean(name = "scanRateLimiter")
    public RateLimiter scanRateLimiter() {
        return RateLimiter.create(10); // 10 permits/second
    }

    @Bean(name = "absenceRequestRateLimiter")
    public RateLimiter absenceRequestRateLimiter() {
        return RateLimiter.create(3); // 3 permits/second
    }
}