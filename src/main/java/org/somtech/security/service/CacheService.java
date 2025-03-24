package org.somtech.security.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;

import java.util.Set;

/**
 * Centralized service for managing cache operations.
 * Provides methods to clear specific caches and groups of related caches.
 */
@Service
public class CacheService {
    private static final Logger log = LoggerFactory.getLogger(CacheService.class);

    private final CacheManager cacheManager;

    @Autowired
    public CacheService(CacheManager cacheManager) {
        this.cacheManager = cacheManager;
    }

    /**
     * Retrieve an object from the cache
     * @param cacheName Name of the cache
     * @param key Cache key
     * @return The cached object, or null if not found
     */
    public Object getFromCache(String cacheName, Object key) {
        Cache cache = cacheManager.getCache(cacheName);
        if (cache != null) {
            Cache.ValueWrapper wrapper = cache.get(key);
            if (wrapper != null) {
                Object value = wrapper.get();
                log.info("Cache hit: {}:{} -> {}", cacheName, key, value != null ? "found" : "null");
                return value;
            } else {
                log.info("Cache miss: {}:{}", cacheName, key);
            }
        } else {
            log.warn("Attempted to get from non-existent cache: {}", cacheName);
        }
        return null;
    }

    /**
     * Store an object in the cache
     * @param cacheName Name of the cache
     * @param key Cache key
     * @param value Value to store
     */
    public void putInCache(String cacheName, Object key, Object value) {
        Cache cache = cacheManager.getCache(cacheName);
        if (cache != null) {
            cache.put(key, value);
            log.info("Cache put: {}:{} -> {}", cacheName, key, value != null ? "value" : "null");
        } else {
            log.warn("Attempted to put in non-existent cache: {}", cacheName);
        }
    }

    /**
     * Programmatically clear a specific cache
     */
    public void clearCache(String cacheName) {
        Cache cache = cacheManager.getCache(cacheName);
        if (cache != null) {
            cache.clear();
            log.info("Cache cleared: {}", cacheName);
        } else {
            log.warn("Attempted to clear non-existent cache: {}", cacheName);
        }
    }

    /**
     * Programmatically clear a specific cache entry
     */
    public void evictCacheEntry(String cacheName, Object key) {
        Cache cache = cacheManager.getCache(cacheName);
        if (cache != null) {
            cache.evict(key);
            log.info("Cache entry evicted: {}:{}", cacheName, key);
        } else {
            log.warn("Attempted to evict from non-existent cache: {}", cacheName);
        }
    }

    /**
     * Clear all caches related to user data
     */
    @Caching(evict = {
            @CacheEvict(value = "userProfile", allEntries = true),
            @CacheEvict(value = "userAttendance", allEntries = true),
            @CacheEvict(value = "userAbsences", allEntries = true),
            @CacheEvict(value = "userList", allEntries = true),
            @CacheEvict(value = "userAccessLevels", allEntries = true),
            @CacheEvict(value = "userTasks", allEntries = true)
    })
    public void clearAllUserCaches() {
        // Also clear programmatically for redundancy
        clearCache("userProfile");
        clearCache("userAttendance");
        clearCache("userAbsences");
        clearCache("userList");
        clearCache("userAccessLevels");
        clearCache("userTasks");
        log.info("All user caches cleared");
    }

    /**
     * Clear all caches related to meeting data
     */
    @Caching(evict = {
            @CacheEvict(value = "meetingList", allEntries = true),
            @CacheEvict(value = "meetingDetails", allEntries = true),
            @CacheEvict(value = "meetingQrCode", allEntries = true),
            @CacheEvict(value = "unattendedMeetings", allEntries = true)
    })
    public void clearAllMeetingCaches() {
        // Also clear programmatically for redundancy
        clearCache("meetingList");
        clearCache("meetingDetails");
        clearCache("meetingQrCode");
        clearCache("unattendedMeetings");
        log.info("All meeting caches cleared");
    }

    /**
     * Clear all caches related to subteam data
     */
    @Caching(evict = {
            @CacheEvict(value = "subteamList", allEntries = true),
            @CacheEvict(value = "subteamDetails", allEntries = true),
            @CacheEvict(value = "subteamTasks", allEntries = true)
    })
    public void clearAllSubteamCaches() {
        // Also clear programmatically for redundancy
        clearCache("subteamList");
        clearCache("subteamDetails");
        clearCache("subteamTasks");
        log.info("All subteam caches cleared");
    }

    /**
     * Clear specific caches related to a user
     */
    @Caching(evict = {
            @CacheEvict(value = "userProfile", key = "#username"),
            @CacheEvict(value = "userAttendance", allEntries = true),
            @CacheEvict(value = "userAbsences", allEntries = true),
            @CacheEvict(value = "userTasks", allEntries = true)
    })
    public void clearUserCaches(Long userId) {
        // Also clear programmatically for redundancy
        String userIdStr = userId.toString();
        evictCacheEntry("userProfile", userIdStr);
        evictCacheEntry("userAccessLevels", userIdStr);
        log.info("User caches cleared for: {}", userId);
    }

    /**
     * Clear specific caches related to a meeting
     */
    @Caching(evict = {
            @CacheEvict(value = "meetingDetails", key = "#token"),
            @CacheEvict(value = "meetingQrCode", key = "#token"),
            @CacheEvict(value = "meetingList", allEntries = true),
            @CacheEvict(value = "unattendedMeetings", allEntries = true)
    })
    public void clearMeetingCaches(String token) {
        // Also clear programmatically for redundancy
        evictCacheEntry("meetingDetails", token);
        evictCacheEntry("meetingQrCode", token);
        clearCache("meetingList");
        clearCache("unattendedMeetings");
        log.info("Meeting caches cleared for token: {}", token);
    }

    /**
     * Clear all caches
     */
    public void clearAllCaches() {
        Set<String> cacheNames = Set.copyOf(cacheManager.getCacheNames());
        cacheNames.forEach(this::clearCache);
        log.info("All {} caches cleared", cacheNames.size());
    }

    /**
     * List all available caches
     * @return Set of cache names
     */
    public Set<String> listCacheNames() {
        return Set.copyOf(cacheManager.getCacheNames());
    }
}