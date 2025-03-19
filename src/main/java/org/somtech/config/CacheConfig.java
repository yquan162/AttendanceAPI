package org.somtech.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.cache.support.SimpleCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Configuration
@EnableCaching
public class CacheConfig {

    @Bean
    public CacheManager cacheManager() {
        SimpleCacheManager cacheManager = new SimpleCacheManager();

        // Combine all caches
        List<Cache> caches = new ArrayList<>();
        caches.addAll(createUserCaches());
        caches.addAll(createMeetingCaches());
        caches.addAll(createSubteamCaches());
        caches.addAll(createAccessLevelCaches());
        caches.addAll(createConfigCaches());

        cacheManager.setCaches(caches);
        return cacheManager;
    }

    /**
     * Creates caches for user-related data
     */
    private List<Cache> createUserCaches() {
        List<Cache> caches = new ArrayList<>();

        // User profile - longer TTL for individual profiles
        caches.add(new CaffeineCache("userProfile",
                Caffeine.newBuilder()
                        .maximumSize(500)
                        .expireAfterWrite(15, TimeUnit.MINUTES)
                        .recordStats()
                        .build()));

        // User access levels
        caches.add(new CaffeineCache("userAccessLevels",
                Caffeine.newBuilder()
                        .maximumSize(500)
                        .expireAfterWrite(30, TimeUnit.MINUTES)
                        .recordStats()
                        .build()));

        return caches;
    }

    /**
     * Creates caches for meeting-related data
     */
    private List<Cache> createMeetingCaches() {
        List<Cache> caches = new ArrayList<>();

        // Meeting QR codes - very long TTL as they rarely change
        caches.add(new CaffeineCache("meetingQrCode",
                Caffeine.newBuilder()
                        .maximumSize(100)
                        .expireAfterWrite(24, TimeUnit.HOURS)
                        .recordStats()
                        .build()));

        return caches;
    }

    /**
     * Creates caches for subteam-related data
     */
    private List<Cache> createSubteamCaches() {
        List<Cache> caches = new ArrayList<>();

        // Subteam details
        caches.add(new CaffeineCache("subteamDetails",
                Caffeine.newBuilder()
                        .maximumSize(100)
                        .expireAfterWrite(10, TimeUnit.MINUTES)
                        .recordStats()
                        .build()));

        return caches;
    }

    /**
     * Creates caches for access level data
     */
    private List<Cache> createAccessLevelCaches() {
        List<Cache> caches = new ArrayList<>();

        // Access levels - long TTL as they rarely change
        caches.add(new CaffeineCache("accessLevels",
                Caffeine.newBuilder()
                        .maximumSize(100)
                        .expireAfterWrite(6, TimeUnit.HOURS)
                        .recordStats()
                        .build()));

        // Access levels by role
        caches.add(new CaffeineCache("accessLevelsByRole",
                Caffeine.newBuilder()
                        .maximumSize(20)
                        .expireAfterWrite(6, TimeUnit.HOURS)
                        .recordStats()
                        .build()));

        // Users with specific access level
        caches.add(new CaffeineCache("usersWithAccessLevel",
                Caffeine.newBuilder()
                        .maximumSize(100)
                        .expireAfterWrite(30, TimeUnit.MINUTES)
                        .recordStats()
                        .build()));

        return caches;
    }

    /**
     * Creates caches for system configuration data
     */
    private List<Cache> createConfigCaches() {
        List<Cache> caches = new ArrayList<>();

        // Registration config - short TTL as it may change
        caches.add(new CaffeineCache("registrationConfig",
                Caffeine.newBuilder()
                        .maximumSize(10)
                        .expireAfterWrite(1, TimeUnit.HOURS)
                        .recordStats()
                        .build()));

        return caches;
    }
}