package org.somtech.config;

import com.google.common.util.concurrent.RateLimiter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RateLimiterConfig {

    @Bean
    public RateLimiter loginRateLimiter() {
        return RateLimiter.create(5); // 5 requests per second
    }
}