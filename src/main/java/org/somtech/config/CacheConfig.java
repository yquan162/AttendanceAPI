package org.somtech.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Configuration
@EnableCaching
public class CacheConfig {

    @Bean
    public CacheManager cacheManager() {
        CaffeineCacheManager cacheManager = new CaffeineCacheManager();

        cacheManager.setCaffeine(Caffeine.newBuilder()
                .maximumSize(500)
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .recordStats());

        // Create cache specifications with different TTLs
        Map<String, Caffeine<Object, Object>> cacheSpecs = new HashMap<>();

        // Configuration data - longer TTL
        cacheSpecs.put("accessLevels", Caffeine.newBuilder()
                .maximumSize(100)
                .expireAfterWrite(6, TimeUnit.HOURS));
        cacheSpecs.put("registrationConfig", Caffeine.newBuilder()
                .maximumSize(10)
                .expireAfterWrite(1, TimeUnit.HOURS));

        // User data - medium TTL
        cacheSpecs.put("userProfile", Caffeine.newBuilder()
                .maximumSize(500)
                .expireAfterWrite(15, TimeUnit.MINUTES));
        cacheSpecs.put("userAccessLevels", Caffeine.newBuilder()
                .maximumSize(500)
                .expireAfterWrite(30, TimeUnit.MINUTES));

        // Meeting data - shorter TTL for active data
        cacheSpecs.put("meetingList", Caffeine.newBuilder()
                .maximumSize(200)
                .expireAfterWrite(10, TimeUnit.MINUTES));
        cacheSpecs.put("meetingDetails", Caffeine.newBuilder()
                .maximumSize(200)
                .expireAfterWrite(5, TimeUnit.MINUTES));

        // QR codes - longer TTL
        cacheSpecs.put("meetingQrCode", Caffeine.newBuilder()
                .maximumSize(100)
                .expireAfterWrite(24, TimeUnit.HOURS));

        // Set default spec for other caches
        cacheManager.setCaffeine(Caffeine.newBuilder()
                .maximumSize(500)
                .expireAfterWrite(10, TimeUnit.MINUTES));

        // Register all cache names
        cacheManager.setCacheNames(Arrays.asList(
                "accessLevels", "accessLevelsByRole", "registrationConfig",
                "userProfile", "userList", "meetingList", "meetingDetails",
                "meetingQrCode", "subteamList", "subteamDetails", "subteamTasks",
                "userTasks", "userAttendance", "userAbsences", "unattendedMeetings",
                "userAccessLevels", "usersWithAccessLevel", "pendingAbsences"
        ));

        return cacheManager;
    }
}