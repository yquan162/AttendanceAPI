package org.somtech.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.somtech.dto.UserAccessLevelDto;
import org.somtech.security.service.AccessLevelService;
import org.somtech.security.RequiresAccessLevel;
import org.somtech.security.service.CacheService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/user-access")
@Tag(name = "User Access Levels", description = "Endpoints for managing user-specific access levels")
public class UserAccessLevelController {

    private final AccessLevelService accessLevelService;
    private final CacheService cacheService;

    @Autowired
    public UserAccessLevelController(
            AccessLevelService accessLevelService,
            CacheService cacheService) {
        this.accessLevelService = accessLevelService;
        this.cacheService = cacheService;
    }

    @PostMapping("/{userId}/{level}")
    @Operation(
            summary = "Assign access level to user",
            description = "Assigns an access level directly to a user, independent of their role"
    )
    @ApiResponse(
            responseCode = "201",
            description = "Access level assigned successfully",
            content = @Content(schema = @Schema(implementation = UserAccessLevelDto.class))
    )
    @ApiResponse(responseCode = "404", description = "User or access level not found")
    @ApiResponse(responseCode = "409", description = "User already has this access level")
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel({0, 1})  // Only SYSADMIN and ADMIN can assign access levels
    public ResponseEntity<UserAccessLevelDto> assignAccessLevelToUser(
            @Parameter(description = "User ID", example = "42")
            @PathVariable Long userId,

            @Parameter(description = "Access level number", example = "2")
            @PathVariable int level,

            @AuthenticationPrincipal UserDetails userDetails) {

        UserAccessLevelDto result = accessLevelService.assignAccessLevelToUser(
                userId,
                level,
                userDetails.getUsername()
        );

        // Clear relevant caches
        cacheService.evictCacheEntry("userAccessLevels", userId.toString());
        cacheService.evictCacheEntry("usersWithAccessLevel", String.valueOf(level));

        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @DeleteMapping("/{userId}/{level}")
    @Operation(
            summary = "Remove access level from user",
            description = "Removes a directly assigned access level from a user"
    )
    @ApiResponse(responseCode = "200", description = "Access level removed successfully")
    @ApiResponse(responseCode = "404", description = "User or access level not found")
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel({0, 1})  // Only SYSADMIN and ADMIN can remove access levels
    public ResponseEntity<Map<String, String>> removeAccessLevelFromUser(
            @Parameter(description = "User ID", example = "42")
            @PathVariable Long userId,

            @Parameter(description = "Access level number", example = "2")
            @PathVariable int level) {

        accessLevelService.removeAccessLevelFromUser(userId, level);

        // Clear relevant caches
        cacheService.evictCacheEntry("userAccessLevels", userId);
        cacheService.evictCacheEntry("usersWithAccessLevel", level);

        return ResponseEntity.ok(Map.of(
                "message", "Access level " + level + " removed from user ID " + userId
        ));
    }

    @GetMapping("/user/{userId}")
    @Operation(
            summary = "Get user's direct access levels",
            description = "Retrieves all access levels directly assigned to a specific user"
    )
    @ApiResponse(
            responseCode = "200",
            description = "User access levels retrieved successfully",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = UserAccessLevelDto.class)))
    )
    @ApiResponse(responseCode = "404", description = "User not found")
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel({0, 1, 2})  // SYSADMIN, ADMIN, and LEAD can view user access levels
    @Cacheable(value = "userAccessLevels", key = "#userId")
    public ResponseEntity<List<UserAccessLevelDto>> getUserAccessLevels(
            @Parameter(description = "User ID", example = "42")
            @PathVariable Long userId) {

        return ResponseEntity.ok(accessLevelService.getUserDirectAccessLevels(userId));
    }

    @GetMapping("/level/{level}")
    @Operation(
            summary = "Get users with access level",
            description = "Retrieves all users who have been directly assigned a specific access level"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Users with access level retrieved successfully",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = UserAccessLevelDto.class)))
    )
    @ApiResponse(responseCode = "404", description = "Access level not found")
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel({0, 1})  // Only SYSADMIN and ADMIN can view all users with a specific access level
    @Cacheable(value = "usersWithAccessLevel", key = "#level")
    public ResponseEntity<List<UserAccessLevelDto>> getUsersWithAccessLevel(
            @Parameter(description = "Access level number", example = "2")
            @PathVariable int level) {

        return ResponseEntity.ok(accessLevelService.getUsersWithAccessLevel(level));
    }
}