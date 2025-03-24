package org.somtech.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.somtech.security.RequiresAccessLevel;
import org.somtech.security.service.CacheService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * Admin controller for managing cache operations
 */
@RestController
@RequestMapping("/api/admin/cache")
@Tag(name = "Cache Management", description = "Admin operations for cache management")
@RequiresAccessLevel(0) // Only system admin
public class CacheManagementController {
    private final CacheManager cacheManager;
    private final CacheService cacheService;

    @Autowired
    public CacheManagementController(CacheManager cacheManager, CacheService cacheService) {
        this.cacheManager = cacheManager;
        this.cacheService = cacheService;
    }

    @PostMapping("/clear/{cacheName}")
    @Operation(summary = "Clear a specific cache")
    @ApiResponse(responseCode = "200", description = "Cache cleared successfully")
    @ApiResponse(responseCode = "404", description = "Cache not found")
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<?> clearCache(@PathVariable String cacheName) {
        if (cacheManager.getCache(cacheName) != null) {
            cacheManager.getCache(cacheName).clear();
            return ResponseEntity.ok(Map.of("message", "Cache '" + cacheName + "' cleared successfully"));
        }
        return ResponseEntity.notFound().build();
    }

    @PostMapping("/clear-all")
    @Operation(summary = "Clear all caches")
    @ApiResponse(responseCode = "200", description = "All caches cleared successfully")
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<?> clearAllCaches() {
        cacheService.clearAllCaches();
        return ResponseEntity.ok(Map.of("message", "All caches cleared successfully"));
    }

    @PostMapping("/clear-category/user")
    @Operation(summary = "Clear all user-related caches")
    @ApiResponse(responseCode = "200", description = "User caches cleared successfully")
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<?> clearUserCaches() {
        cacheService.clearAllUserCaches();
        return ResponseEntity.ok(Map.of("message", "User caches cleared successfully"));
    }

    @PostMapping("/clear-category/meeting")
    @Operation(summary = "Clear all meeting-related caches")
    @ApiResponse(responseCode = "200", description = "Meeting caches cleared successfully")
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<?> clearMeetingCaches() {
        cacheService.clearAllMeetingCaches();
        return ResponseEntity.ok(Map.of("message", "Meeting caches cleared successfully"));
    }

    @PostMapping("/clear-category/subteam")
    @Operation(summary = "Clear all subteam-related caches")
    @ApiResponse(responseCode = "200", description = "Subteam caches cleared successfully")
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<?> clearSubteamCaches() {
        cacheService.clearAllSubteamCaches();
        return ResponseEntity.ok(Map.of("message", "Subteam caches cleared successfully"));
    }

    @GetMapping("/list")
    @Operation(summary = "List all available caches")
    @ApiResponse(responseCode = "200", description = "List of caches retrieved successfully")
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<Map<String, Object>> listCaches() {
        Map<String, Object> result = new TreeMap<>();

        cacheManager.getCacheNames().forEach(name -> {
            Map<String, Object> cacheInfo = new HashMap<>();

            // Get cache details if available
            if (cacheManager.getCache(name) instanceof CaffeineCache) {
                CaffeineCache caffeineCache = (CaffeineCache) cacheManager.getCache(name);
                if (caffeineCache != null) {
                    com.github.benmanes.caffeine.cache.Cache<Object, Object> nativeCache =
                            (com.github.benmanes.caffeine.cache.Cache<Object, Object>) caffeineCache.getNativeCache();

                    cacheInfo.put("size", nativeCache.estimatedSize());
                    cacheInfo.put("stats", nativeCache.stats().toString());
                }
            } else {
                cacheInfo.put("type", "Unknown");
            }

            result.put(name, cacheInfo);
        });

        return ResponseEntity.ok(result);
    }
}