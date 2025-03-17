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
        List<Cache> caches = new ArrayList<>();

        // Add caches with custom configurations
        caches.add(new CaffeineCache("accessLevels",
                Caffeine.newBuilder()
                        .maximumSize(100)
                        .expireAfterWrite(6, TimeUnit.HOURS)
                        .recordStats()
                        .build()));

        caches.add(new CaffeineCache("registrationConfig",
                Caffeine.newBuilder()
                        .maximumSize(10)
                        .expireAfterWrite(1, TimeUnit.HOURS)
                        .recordStats()
                        .build()));

        caches.add(new CaffeineCache("userProfile",
                Caffeine.newBuilder()
                        .maximumSize(500)
                        .expireAfterWrite(50, TimeUnit.MILLISECONDS)
                        .recordStats()
                        .build()));

        caches.add(new CaffeineCache("userAccessLevels",
                Caffeine.newBuilder()
                        .maximumSize(500)
                        .expireAfterWrite(30, TimeUnit.MINUTES)
                        .recordStats()
                        .build()));

        caches.add(new CaffeineCache("meetingList",
                Caffeine.newBuilder()
                        .maximumSize(200)
                        .expireAfterWrite(10, TimeUnit.MINUTES)
                        .recordStats()
                        .build()));

        caches.add(new CaffeineCache("meetingDetails",
                Caffeine.newBuilder()
                        .maximumSize(200)
                        .expireAfterWrite(5, TimeUnit.MINUTES)
                        .recordStats()
                        .build()));

        caches.add(new CaffeineCache("meetingQrCode",
                Caffeine.newBuilder()
                        .maximumSize(100)
                        .expireAfterWrite(24, TimeUnit.HOURS)
                        .recordStats()
                        .build()));

        // Add default configuration for remaining caches
        List<String> remainingCacheNames = List.of(
                "accessLevelsByRole", "userList", "subteamList",
                "subteamDetails", "subteamTasks", "userTasks",
                "userAttendance", "userAbsences", "unattendedMeetings",
                "usersWithAccessLevel", "pendingAbsences"
        );

        for (String cacheName : remainingCacheNames) {
            caches.add(new CaffeineCache(cacheName,
                    Caffeine.newBuilder()
                            .maximumSize(500)
                            .expireAfterWrite(10, TimeUnit.MINUTES)
                            .recordStats()
                            .build()));
        }

        cacheManager.setCaches(caches);
        return cacheManager;
    }
}