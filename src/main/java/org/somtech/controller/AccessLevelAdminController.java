package org.somtech.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.somtech.dto.AccessLevelDto;
import org.somtech.model.entity.AccessLevel;
import org.somtech.repository.AccessLevelRepository;
import org.somtech.security.AccessLevelService;
import org.somtech.security.RequiresAccessLevel;
import org.somtech.security.CacheService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin/access-levels")
@Tag(name = "Access Level Management", description = "API endpoints for managing access levels")
public class AccessLevelAdminController {

    private final AccessLevelRepository accessLevelRepository;
    private final AccessLevelService accessLevelService;
    private final CacheService cacheService;

    @Autowired
    public AccessLevelAdminController(
            AccessLevelRepository accessLevelRepository,
            AccessLevelService accessLevelService,
            CacheService cacheService) {
        this.accessLevelRepository = accessLevelRepository;
        this.accessLevelService = accessLevelService;
        this.cacheService = cacheService;
    }

    @GetMapping
    @Operation(summary = "Get all access levels", description = "Retrieves all access levels in the system")
    @ApiResponse(responseCode = "200", description = "Access levels retrieved successfully")
    @SecurityRequirement(name = "Bearer Authentication")
    @Cacheable(value = "accessLevels", key = "'all'")
    @RequiresAccessLevel(0) // Only system admins (level 0) can view all access levels
    public ResponseEntity<List<AccessLevelDto>> getAllAccessLevels() {
        List<AccessLevel> accessLevels = accessLevelService.getAllAccessLevels();
        List<AccessLevelDto> accessLevelDtos = accessLevels.stream()
                .map(AccessLevelDto::new)
                .collect(Collectors.toList());
        return ResponseEntity.ok(accessLevelDtos);
    }

    @GetMapping("/{level}")
    @Cacheable(value = "accessLevels", key = "#level")
    @Operation(summary = "Get access level by level number", description = "Retrieves a specific access level")
    @ApiResponse(responseCode = "200", description = "Access level retrieved successfully")
    @ApiResponse(responseCode = "404", description = "Access level not found")
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel(0)
    public ResponseEntity<AccessLevelDto> getAccessLevel(@PathVariable int level) {
        return accessLevelRepository.findByLevel(level)
                .map(accessLevel -> ResponseEntity.ok(new AccessLevelDto(accessLevel)))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Access level not found"));
    }

    @PostMapping
    @Operation(summary = "Create new access level", description = "Creates a new access level")
    @ApiResponse(responseCode = "201", description = "Access level created successfully")
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel(0)
    public ResponseEntity<AccessLevelDto> createAccessLevel(@RequestBody AccessLevel accessLevel) {
        // Check if level already exists
        if (accessLevelRepository.findByLevel(accessLevel.getLevel()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Access level already exists");
        }

        AccessLevel savedLevel = accessLevelRepository.save(accessLevel);

        // Clear all access level caches
        cacheService.clearAllCaches();

        return ResponseEntity.status(HttpStatus.CREATED).body(new AccessLevelDto(savedLevel));
    }

    @PutMapping("/{level}")
    @Operation(summary = "Update access level", description = "Updates an existing access level")
    @ApiResponse(responseCode = "200", description = "Access level updated successfully")
    @ApiResponse(responseCode = "404", description = "Access level not found")
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel(0)
    public ResponseEntity<AccessLevelDto> updateAccessLevel(@PathVariable int level, @RequestBody AccessLevel accessLevel) {
        return accessLevelRepository.findByLevel(level)
                .map(existing -> {
                    // Don't allow changing the level number itself
                    existing.setName(accessLevel.getName());
                    existing.setDescription(accessLevel.getDescription());
                    AccessLevel updated = accessLevelRepository.save(existing);

                    // Clear specific cache entries
                    cacheService.evictCacheEntry("accessLevels", level);
                    cacheService.evictCacheEntry("accessLevels", "all");

                    return ResponseEntity.ok(new AccessLevelDto(updated));
                })
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Access level not found"));
    }

    @DeleteMapping("/{level}")
    @Operation(summary = "Delete access level", description = "Deletes an access level")
    @ApiResponse(responseCode = "204", description = "Access level deleted successfully")
    @ApiResponse(responseCode = "404", description = "Access level not found")
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel(0)
    public ResponseEntity<Void> deleteAccessLevel(@PathVariable int level) {
        return accessLevelRepository.findByLevel(level)
                .map(existing -> {
                    accessLevelRepository.delete(existing);

                    // Clear all access level caches
                    cacheService.clearAllCaches();

                    return ResponseEntity.noContent().<Void>build();
                })
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Access level not found"));
    }

    @GetMapping("/roles/{role}")
    @Operation(summary = "Get role access levels", description = "Retrieves all access levels assigned to a role")
    @ApiResponse(responseCode = "200", description = "Role access levels retrieved successfully")
    @SecurityRequirement(name = "Bearer Authentication")
    @Cacheable(value = "accessLevelsByRole", key = "#role")
    @RequiresAccessLevel(0)
    public ResponseEntity<List<AccessLevelDto>> getRoleAccessLevels(@PathVariable String role) {
        List<AccessLevel> accessLevels = accessLevelService.getRoleAccessLevels(role);
        List<AccessLevelDto> accessLevelDtos = accessLevels.stream()
                .map(AccessLevelDto::new)
                .collect(Collectors.toList());
        return ResponseEntity.ok(accessLevelDtos);
    }

    @PostMapping("/roles/{role}/{level}")
    @Operation(summary = "Assign access level to role", description = "Assigns an access level to a role")
    @ApiResponse(responseCode = "200", description = "Access level assigned successfully")
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel(0)
    public ResponseEntity<Map<String, String>> assignAccessLevelToRole(
            @PathVariable String role,
            @PathVariable int level) {

        accessLevelService.assignAccessLevelToRole(role, level);

        // Clear all relevant caches
        cacheService.evictCacheEntry("accessLevelsByRole", role);
        cacheService.evictCacheEntry("accessLevels", "all");

        return ResponseEntity.ok(Map.of("message", "Access level " + level + " assigned to role " + role));
    }

    @DeleteMapping("/roles/{role}/{level}")
    @Operation(summary = "Remove access level from role", description = "Removes an access level from a role")
    @ApiResponse(responseCode = "200", description = "Access level removed successfully")
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel(0)
    public ResponseEntity<Map<String, String>> removeAccessLevelFromRole(
            @PathVariable String role,
            @PathVariable int level) {

        accessLevelService.removeAccessLevelFromRole(role, level);

        // Clear all relevant caches
        cacheService.evictCacheEntry("accessLevelsByRole", role);
        cacheService.evictCacheEntry("accessLevels", "all");

        return ResponseEntity.ok(Map.of("message", "Access level " + level + " removed from role " + role));
    }
}