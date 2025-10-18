package org.somtech.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.somtech.dto.*;
import org.somtech.model.entity.*;
import org.somtech.model.enumerated.AbsenceStatus;
import org.somtech.model.enumerated.AttendanceStatus;
import org.somtech.model.enumerated.MeetingScope;
import org.somtech.model.request.*;
import org.somtech.model.response.PaginatedResponse;
import org.somtech.repository.*;
import org.somtech.security.RequiresAccessLevel;
import org.somtech.service.CacheService;
import org.somtech.service.SubteamService;
import org.somtech.service.UserAutocompleteService;
import org.somtech.util.PageableUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/admin")
@Tag(
        name = "Admin",
        description = "User management operations (Admin only)"
)
@RequiresAccessLevel({0, 1})
public class AdminController {

    private final UserRepository userRepository;
    private final AbsenceRequestRepository absenceRequestRepository;
    private final AttendanceRepository attendanceRepository;
    private final MeetingRepository meetingRepository;
    private final SubteamRepository subteamRepository;
    private final SubtaskRepository subtaskRepository;
    private final SubteamCoLeadRepository subteamCoLeadRepository;
    private final SubteamMemberRepository subteamMemberRepository;
    private final SubtaskAssigneeRepository subtaskAssigneeRepository;
    private final PasswordEncoder passwordEncoder;
    private final CacheService cacheService;
    private final SubteamService subteamService;
    private final UserAutocompleteService userAutocompleteService;

    private static final Logger log = LoggerFactory.getLogger(AdminController.class);

    @Autowired
    public AdminController(
            UserRepository userRepository,
            AbsenceRequestRepository absenceRequestRepository,
            AttendanceRepository attendanceRepository,
            PasswordEncoder passwordEncoder,
            MeetingRepository meetingRepository,
            SubteamRepository subteamRepository,
            SubtaskRepository subtaskRepository,
            SubteamCoLeadRepository subteamCoLeadRepository,
            SubteamMemberRepository subteamMemberRepository,
            SubtaskAssigneeRepository subtaskAssigneeRepository,
            CacheService cacheService,
            SubteamService subteamService,
            UserAutocompleteService userAutocompleteService
    ) {
        this.userRepository = userRepository;
        this.absenceRequestRepository = absenceRequestRepository;
        this.attendanceRepository = attendanceRepository;
        this.passwordEncoder = passwordEncoder;
        this.meetingRepository = meetingRepository;
        this.subteamRepository = subteamRepository;
        this.subtaskRepository = subtaskRepository;
        this.subteamCoLeadRepository = subteamCoLeadRepository;
        this.subteamMemberRepository = subteamMemberRepository;
        this.subtaskAssigneeRepository = subtaskAssigneeRepository;
        this.cacheService = cacheService;
        this.subteamService = subteamService;
        this.userAutocompleteService = userAutocompleteService;
    }

    @Operation(
            summary = "List all users",
            description = "Retrieve paginated list of all system users",
            parameters = {
                    @Parameter(name = "page", description = "Page number (0-based)", example = "0"),
                    @Parameter(name = "size", description = "Items per page", example = "10"),
                    @Parameter(name = "sort", description = "Sort field,direction", example = "username,asc")
            }
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Users retrieved",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = PaginatedResponse.class)
                    )
            ),
            @ApiResponse(responseCode = "401",
                    description = "Unauthorized"
            ),
            @ApiResponse(responseCode = "403",
                    description = "Insufficient privileges"
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @GetMapping("/users")
    @RequiresAccessLevel({0, 1, 2})
    public ResponseEntity<PaginatedResponse<?>> getAllUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "username,asc") String sort) {

        // Create a simple local record for the response
        record UserDetailsResponse(
                Long id,
                String username,
                String role,
                String realName,
                String email) {}

        String[] sortParams = sort.split(",");
        Sort.Direction direction = Sort.Direction.fromString(sortParams[1]);
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortParams[0]));

        Page<User> usersPage = userRepository.findAll(pageable);

        List<UserDetailsResponse> content = usersPage.getContent()
                .stream()
                .map(user -> new UserDetailsResponse(
                        user.getId(),
                        user.getUsername(),
                        user.getRole(),
                        user.getRealName(),
                        user.getEmail()))
                .toList();

        PaginatedResponse<?> response = new PaginatedResponse<>(usersPage, content, null);

        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Delete user",
            description = "Permanently remove a user from the system"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User deleted"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Insufficient privileges"),
            @ApiResponse(responseCode = "404", description = "User not found")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @DeleteMapping("/users/{id}")
    @Transactional
    public ResponseEntity<?> deleteUser(@PathVariable Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        if (user.getRole().equals("ROLE_SYSADMIN")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot delete sysadmin user");
        }
        if (user.getId() == 2) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot delete original admin user");
        }

        try {
            // 1. If user is a lead of any subteam, remove them
            List<Subteam> leadSubteams = subteamRepository.findByLeadId(id);
            for (Subteam subteam : leadSubteams) {
                subteamService.removeLead(subteam.getId());
            }

            // 2. If user is a co-lead of any subteam, remove them
            List<SubteamCoLead> coLeadRoles = subteamCoLeadRepository.findByUserId(id);
            for (SubteamCoLead coLead : coLeadRoles) {
                subteamService.removeCoLead(coLead.getSubteam().getId(), id);
            }

            // 3. If user is a member of any subteam, remove them
            List<SubteamMember> memberRoles = subteamMemberRepository.findByUserId(id);
            for (SubteamMember member : memberRoles) {
                subteamService.removeMember(member.getSubteam().getId(), id);
            }

            // 4. Remove from subtask assignees
            subtaskAssigneeRepository.deleteByUserId(id);

            // 5. Remove from subteam roles
            subteamCoLeadRepository.deleteByUserId(id);
            subteamMemberRepository.deleteByUserId(id);

            // 6. Remove attendance records
            attendanceRepository.deleteByUserId(id);

            // 7. Remove absence requests
            absenceRequestRepository.deleteByUserId(id);

            // 8. Finally delete the user
            userRepository.delete(user);

            // Clear everything
            cacheService.clearAllCaches();

            return ResponseEntity.ok().build();
        } catch (Exception e) {
            // Log the error and return a more informative error message
            log.error("Error deleting user with ID {}: {}", id, e.getMessage(), e);
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Failed to delete user: " + e.getMessage()
            );
        }
    }

    @PutMapping("/users/{id}/role")
    @Operation(
            summary = "Update user role",
            description = "Modify user privileges (ADMIN/USER)",
            tags = {"Admin"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Role updated successfully"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid role specified"
            ),
            @ApiResponse(responseCode = "404",
                    description = "User not found"
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<UserDto> updateUserRole(@PathVariable Long id, @RequestBody RoleUpdateRequest roleUpdateRequest) {
        User user1 = userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        // Check if the user is a sysadmin
        if (user1.getRole().equals("ROLE_SYSADMIN")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot modify sysadmin user");
        }
        if (user1.getId() == 2) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot modify original admin user");
        }
        String newRole = roleUpdateRequest.getNewRole();
        if (!List.of("USER", "ADMIN", "LEAD", "COLEAD").contains(newRole)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid role. Valid values: USER, ADMIN, LEAD, COLEAD"
            );
        }
        return userRepository.findById(id)
                .map(user -> {
                    // Ensure the role string starts with "ROLE_"
                    user.setRole(newRole.startsWith("ROLE_") ? newRole : "ROLE_" + newRole);
                    User updatedUser = userRepository.save(user);

                    // Clear user caches - UPDATED
                    cacheService.evictCacheEntry("userProfile", user.getId().toString());
                    cacheService.evictCacheEntry("userAccessLevels", user.getUsername());
                    cacheService.evictCacheEntry("userAccessLevels", id);

                    return ResponseEntity.ok(new UserDto(
                            updatedUser.getId(),
                            updatedUser.getUsername(),
                            updatedUser.getRole()));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/absences")
    @Operation(
            summary = "List pending absence requests",
            description = "Retrieve unprocessed absence requests with user details",
            tags = {"Admin"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Pending requests with user details"
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<PaginatedResponse<AbsenceRequestDto>> getPendingAbsenceRequests(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Pageable pageable = PageRequest.of(page, size);
        Page<AbsenceRequest> requestsPage = absenceRequestRepository.findByStatus(AbsenceStatus.PENDING, pageable);

        List<AbsenceRequestDto> content = requestsPage.getContent()
                .stream()
                .map(AbsenceRequestDto::new)
                .toList();

        PaginatedResponse<AbsenceRequestDto> response = new PaginatedResponse<>(requestsPage, content, null);

        return ResponseEntity.ok(response);
    }

    @SecurityRequirement(name = "Bearer Authentication")
    @PutMapping("/absences/{id}")
    @Operation(
            summary = "Process absence request",
            description = "Approve/deny absence requests with full user context",
            tags = {"Admin"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Request updated"
            )
    })
    public ResponseEntity<AbsenceRequestDto> reviewAbsenceRequest(
            @PathVariable Long id,
            @RequestBody AbsenceRequestResponseDto response) {

        AbsenceRequest absenceRequest = absenceRequestRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Absence request not found"));

        try {
            AbsenceStatus status = AbsenceStatus.valueOf(response.getStatus().toUpperCase());
            absenceRequest.setStatus(status);
            absenceRequest.setAdminComment(response.getAdminComment());

            Long userId = absenceRequest.getUser().getId();
            String username = absenceRequest.getUser().getUsername();

            if (status == AbsenceStatus.APPROVED) {
                User user = absenceRequest.getUser();
                Meeting meeting = absenceRequest.getMeeting();

                attendanceRepository.findByUserIdAndMeetingId(user.getId(), meeting.getId())
                        .ifPresentOrElse(
                                att -> {
                                    att.setStatus(AttendanceStatus.EXCUSED);
                                    attendanceRepository.save(att);
                                },
                                () -> {
                                    org.somtech.model.entity.Attendance excusedAttendance = new org.somtech.model.entity.Attendance();
                                    excusedAttendance.setUser(user);
                                    excusedAttendance.setMeeting(meeting);
                                    excusedAttendance.setStatus(AttendanceStatus.EXCUSED);
                                    excusedAttendance.setTimestamp(LocalDateTime.now());
                                    attendanceRepository.save(excusedAttendance);
                                }
                        );
            }

            AbsenceRequest updatedRequest = absenceRequestRepository.save(absenceRequest);

            // Clear relevant caches - UPDATED
            cacheService.clearCache("pendingAbsences");
            cacheService.evictCacheEntry("userProfile", userId.toString());

            return ResponseEntity.ok(new AbsenceRequestDto(updatedRequest));
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid status");
        }
    }

    @GetMapping("/absences/all")
    @Operation(
            summary = "List all absence requests",
            description = "Retrieve complete history of absence requests with user details",
            tags = {"Admin"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "All requests with user details"
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<PaginatedResponse<AbsenceRequestDto>> getAllAbsenceRequests(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt,desc") String sort) {

        String[] sortParams = sort.split(",");
        Sort.Direction direction = Sort.Direction.fromString(sortParams[1]);
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortParams[0]));

        Page<AbsenceRequest> absencePage = absenceRequestRepository.findAll(pageable);

        List<AbsenceRequestDto> content = absencePage.getContent()
                .stream()
                .map(AbsenceRequestDto::new)
                .collect(Collectors.toList());

        PaginatedResponse<AbsenceRequestDto> response = new PaginatedResponse<>(absencePage, content, null);

        return ResponseEntity.ok(response);
    }

    @PutMapping("/users/{id}/username")
    @Operation(
            summary = "Update username",
            description = "Change user's login identifier",
            tags = {"Admin"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Username updated"
            ),
            @ApiResponse(responseCode = "409", description = "Username exists")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<UserDto> updateUsername(
            @Parameter(description = "User ID", example = "1")
            @PathVariable Long id,
            @Valid @RequestBody UsernameUpdateRequest request
    ) {

        User user1 = userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        // Check if the user is a sysadmin
        if (user1.getRole().equals("ROLE_SYSADMIN")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot modify sysadmin user");
        }
        if (user1.getId() == 2) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot modify original admin user");
        }
        return userRepository.findById(id)
                .map(user -> {
                    if (userRepository.existsByUsername(request.getNewUsername())) {
                        throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already exists");
                    }

                    String oldUsername = user.getUsername();
                    user.setUsername(request.getNewUsername());
                    User updatedUser = userRepository.save(user);

                    // Clear user caches - UPDATED
                    cacheService.evictCacheEntry("userProfile", user.getId().toString());
                    cacheService.evictCacheEntry("userAccessLevels", oldUsername);
                    cacheService.evictCacheEntry("userAccessLevels", request.getNewUsername());

                    return ResponseEntity.ok(new UserDto(
                            updatedUser.getId(),
                            updatedUser.getUsername(),
                            updatedUser.getRole()
                    ));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/users/{id}/password")
    @Operation(
            summary = "Reset password",
            description = "Force-set user password",
            tags = {"Admin"}
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Password updated"),
            @ApiResponse(responseCode = "404",
                    description = "User not found"
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<?> resetPassword(
            @Parameter(description = "User ID", example = "1")
            @PathVariable Long id,
            @RequestBody @Valid PasswordResetRequest request
    ) {
        User user1 = userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        // Check if the user is a sysadmin
        if (user1.getRole().equals("ROLE_SYSADMIN")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot modify sysadmin account");
        }
        if (user1.getId() == 2) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot modify original admin account");
        }
        return userRepository.findById(id)
                .map(user -> {
                    user.setPassword(passwordEncoder.encode(request.getNewPassword()));
                    userRepository.save(user);
                    return ResponseEntity.ok().build();
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/users/{id}/email")
    @Operation(
            summary = "Update user email",
            description = "Update any user's email (Admin only, no TOTP required)",
            tags = {"Admin"}
    )
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<?> updateUserEmail(
            @PathVariable Long id,
            @Valid @RequestBody UpdateEmailRequest request) {

        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        // Prevent modification of protected accounts
        if (user.isSysAdmin() || user.getId() == 2) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Cannot modify protected account"
            );
        }

        // Check if email is already in use by another user
        if (userRepository.existsByEmail(request.getEmail()) &&
                !user.getEmail().equals(request.getEmail())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Email already exists"
            );
        }

        user.setEmail(request.getEmail());
        userRepository.save(user);

        // Clear user profile caches - UPDATED
        cacheService.evictCacheEntry("userProfile", user.getId().toString());

        return ResponseEntity.ok().build();
    }

    @PutMapping("/users/{id}/real-name")
    @Operation(
            summary = "Update user real name",
            description = "Update any user's real name (Admin only)",
            tags = {"Admin"}
    )
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<?> updateUserRealName(
            @PathVariable Long id,
            @Valid @RequestBody UpdateRealNameRequest request) {

        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        // Prevent modification of protected accounts
        if (user.isSysAdmin() || user.getId() == 2) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Cannot modify protected account"
            );
        }

        user.setRealName(request.getRealName());
        userRepository.save(user);

        // Clear user profile caches - UPDATED
        cacheService.evictCacheEntry("userProfile", user.getId().toString());

        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/attendance/{username}/{meetingToken}")
    @Operation(
            summary = "Remove attendance record",
            description = "Delete a user's attendance for a specific meeting",
            tags = {"Admin"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Attendance removed successfully"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "User/meeting not found or no attendance record"
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel({0, 1, 2})
    public ResponseEntity<?> removeAttendance(
            @Parameter(description = "Username of user to modify", example = "john_doe")
            @PathVariable String username,

            @Parameter(description = "Meeting token from QR code", example = "550e8400-e29b-41d4-a716-446655440000")
            @PathVariable String meetingToken) {

        // Find user
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        // Find meeting
        Meeting meeting = meetingRepository.findByToken(meetingToken)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Meeting not found"));

        // Find and delete attendance
        attendanceRepository.findByUserIdAndMeetingId(user.getId(), meeting.getId())
                .ifPresentOrElse(
                        attendance -> {
                            attendanceRepository.delete(attendance);

                            // Optional: Delete related approved absence requests
                            absenceRequestRepository.findByUserAndMeeting(user, meeting)
                                    .ifPresent(ar -> {
                                        if (ar.getStatus() == AbsenceStatus.APPROVED) {
                                            absenceRequestRepository.delete(ar);
                                        }
                                    });
                        },
                        () -> {
                            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Attendance record not found");
                        }
                );

        // Clear relevant caches - UPDATED
        cacheService.evictCacheEntry("userProfile", user.getId().toString());

        return ResponseEntity.ok().build();
    }

    @PostMapping("/attendance/{username}/{meetingToken}")
    @Operation(
            summary = "Add attendance record",
            description = "Manually create attendance record for a user and meeting",
            tags = {"Admin"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Attendance created successfully"
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Attendance already exists"
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel({0, 1, 2})
    public ResponseEntity<AttendanceDto> addAttendance(
            @Parameter(description = "Username to add attendance for", example = "john_doe")
            @PathVariable String username,

            @Parameter(description = "Meeting token from QR code", example = "550e8400-e29b")
            @PathVariable String meetingToken) {

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        Meeting meeting = meetingRepository.findByToken(meetingToken)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Meeting not found"));

        // Check for existing attendance
        if (attendanceRepository.existsByUserIdAndMeetingId(user.getId(), meeting.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Attendance record already exists");
        }

        // Create new attendance record
        Attendance attendance = new Attendance();
        attendance.setUser(user);
        attendance.setMeeting(meeting);
        attendance.setTimestamp(LocalDateTime.now(ZoneOffset.UTC));
        attendance.setStatus(AttendanceStatus.PRESENT);
        Attendance savedAttendance = attendanceRepository.save(attendance);

        // Clean up any approved absence requests
        absenceRequestRepository.findByUserAndMeeting(user, meeting)
                .ifPresent(ar -> {
                    if (ar.getStatus() == AbsenceStatus.APPROVED) {
                        absenceRequestRepository.delete(ar);
                    }
                });

        // Clear relevant caches - UPDATED
        cacheService.evictCacheEntry("userProfile", user.getId().toString());

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new AttendanceDto(
                        savedAttendance.getUser().getId(),
                        savedAttendance.getUser().getUsername(),
                        savedAttendance.getUser().getRealName(),
                        savedAttendance.getTimestamp(),
                        savedAttendance.getStatus().toString()
                ));
    }

    @GetMapping("/users/{identifier}")
    @Operation(
            summary = "Get user profile",
            description = "Retrieve user details by username or ID (Admin only)",
            tags = {"Admin"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "User profile retrieved"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "User not found"
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel({0, 1, 2})
    public ResponseEntity<UserProfileDto> getUserProfile(@PathVariable String identifier) {
        // First, determine if this is a username or ID
        User user;
        Long userId = null;

        try {
            // Try to parse as Long (ID)
            userId = Long.parseLong(identifier);
            user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        } catch (NumberFormatException e) {
            // Not a number, treat as username
            user = userRepository.findByUsername(identifier)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
            userId = user.getId();
        }

        // Use the numeric ID as the canonical cache key
        String cacheKey = userId.toString();

        // Check cache using the canonical key
        Object cachedProfile = cacheService.getFromCache("userProfile", cacheKey);
        if (cachedProfile != null) {
            return ResponseEntity.ok((UserProfileDto) cachedProfile);
        }

        // If not in cache, load the full profile
        List<Attendance> attendances = attendanceRepository.findByUserIdWithMeeting(userId);
        List<AbsenceRequest> absenceRequests = absenceRequestRepository.findByUser(user);

        // Get subteam roles and assigned tasks
        List<Subteam> leadSubteams = subteamRepository.findByLeadId(userId);
        List<SubteamCoLead> coLeadSubteams = subteamCoLeadRepository.findByUserId(userId);
        List<SubteamMember> memberSubteams = subteamMemberRepository.findByUserId(userId);
        List<Subtask> assignedTasks = subtaskRepository.findAllByAssigneeId(userId);

        UserProfileDto profileDto = buildUserProfileDto(user, attendances, absenceRequests,
                leadSubteams, coLeadSubteams, memberSubteams, assignedTasks);

        // Store only using the canonical key (user ID)
        cacheService.putInCache("userProfile", cacheKey, profileDto);

        return ResponseEntity.ok(profileDto);
    }

    private UserProfileDto buildUserProfileDto(User user,
                                               List<Attendance> attendances,
                                               List<AbsenceRequest> absenceRequests,
                                               List<Subteam> leadSubteams,
                                               List<SubteamCoLead> coLeadSubteams,
                                               List<SubteamMember> memberSubteams,
                                               List<Subtask> assignedTasks) {

        // Existing points calculation
        int totalPoints = attendances.stream()
                .filter(att -> att.getStatus() == AttendanceStatus.PRESENT)
                .mapToInt(att -> att.getMeeting().getPoints())
                .sum();

        long pendingAbsences = absenceRequests.stream()
                .filter(ar -> ar.getStatus() == AbsenceStatus.PENDING)
                .count();

        // Build subteam roles
        List<UserProfileDto.SubteamRole> subteamRoles = new ArrayList<>();

        leadSubteams.forEach(subteam -> subteamRoles.add(
                new UserProfileDto.SubteamRole(
                        subteam.getId(),
                        subteam.getName(),
                        "LEAD"
                )));

        coLeadSubteams.forEach(coLead -> subteamRoles.add(
                new UserProfileDto.SubteamRole(
                        coLead.getSubteam().getId(),
                        coLead.getSubteam().getName(),
                        "CO_LEAD"
                )));

        memberSubteams.forEach(member -> subteamRoles.add(
                new UserProfileDto.SubteamRole(
                        member.getSubteam().getId(),
                        member.getSubteam().getName(),
                        "MEMBER"
                )));

        // Build assigned tasks
        List<UserProfileDto.SubtaskInfo> taskInfo = assignedTasks.stream()
                .map(task -> new UserProfileDto.SubtaskInfo(
                        task.getId(),
                        task.getTitle(),
                        task.getStatus(),
                        task.getDueDate(),
                        task.getSubteam().getName(),
                        task.getCreatedBy().getUsername(),
                        task.getCreatedBy().getRealName(),
                        task.getCreatedBy().getEmail()
                ))
                .toList();

        return new UserProfileDto(
                user.getId(),
                user.getUsername(),
                user.getRole(),
                totalPoints,
                pendingAbsences,
                user.isTotpEnabled(),
                user.getRealName(),
                user.getEmail(),
                subteamRoles,
                taskInfo
        );
    }
    @GetMapping("/users/search")
    @Operation(
            summary = "Search users",
            description = "Search users by username, real name, or email for autocomplete using a trie-based approach",
            parameters = {
                    @Parameter(name = "query", description = "Search term", example = "john"),
                    @Parameter(name = "page", description = "Page number (0-based)", example = "0"),
                    @Parameter(name = "size", description = "Page size", example = "10"),
                    @Parameter(name = "sort", description = "Sort fields, e.g. username,asc", example = "username,asc")
            }
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Users matching search criteria",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = PaginatedResponse.class)
                    )
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel({0, 1, 2})
    public ResponseEntity<PaginatedResponse<UserAutocompleteDto>> searchUsers(
            @RequestParam String query,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String[] sort) {

        Map<String, String> validSortProperties = PageableUtils.createSortPropertyMap(
                "username", "realName", "email", "role", "id"
        );

        Pageable pageable = PageableUtils.createSecurePageable(
                page, size, sort, validSortProperties, "username"
        );

        Page<UserAutocompleteDto> resultPage = userAutocompleteService.search(query, pageable);

        Map<String, Object> metadata = new HashMap<>();
        metadata.put("query", query);
        metadata.put("searchType", "trie-based");

        PaginatedResponse<UserAutocompleteDto> response =
                new PaginatedResponse<>(resultPage, resultPage.getContent(), metadata);

        return ResponseEntity.ok(response);
    }
    @GetMapping("/users/{identifier}/unattended-meetings")
    @Operation(
            summary = "Get user's unattended meetings",
            description = "Retrieve meetings that a user should have attended but didn't (Admin only)",
            parameters = {
                    @Parameter(name = "identifier", description = "Username or User ID", example = "john_doe"),
                    @Parameter(name = "page", description = "Page number (0-based)", example = "0"),
                    @Parameter(name = "size", description = "Items per page", example = "10"),
                    @Parameter(name = "sort", description = "Sort field,direction", example = "createdAt,desc")
            }
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Unattended meetings retrieved",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = PaginatedResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "User not found"
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel({0, 1, 2})
    public ResponseEntity<PaginatedResponse<MeetingDto>> getUserUnattendedMeetings(
            @PathVariable String identifier,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt,desc") String sort) {

        // Find user by username or ID
        User user = findUserByIdentifier(identifier);

        // Get user's subteam information
        List<String> subteamNames = new ArrayList<>();
        List<Long> subteamIds = new ArrayList<>();

        // Collect subteam names and IDs from all relationships
        user.getLeadingSubteams().forEach(subteam -> {
            subteamNames.add(subteam.getName());
            subteamIds.add(subteam.getId());
        });

        user.getCoLeadingSubteams().forEach(coLead -> {
            String name = coLead.getSubteam().getName();
            Long id = coLead.getSubteam().getId();
            if (!subteamNames.contains(name)) {
                subteamNames.add(name);
            }
            if (!subteamIds.contains(id)) {
                subteamIds.add(id);
            }
        });

        user.getMemberSubteams().forEach(member -> {
            String name = member.getSubteam().getName();
            Long id = member.getSubteam().getId();
            if (!subteamNames.contains(name)) {
                subteamNames.add(name);
            }
            if (!subteamIds.contains(id)) {
                subteamIds.add(id);
            }
        });

        // Create pagination
        String[] sortParams = sort.split(",");
        Sort.Direction direction = Sort.Direction.fromString(sortParams[1]);
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortParams[0]));

        // Get unattended meetings
        Page<Meeting> meetingsPage = meetingRepository.findRelevantMeetingsNotAttendedByUser(
                user, subteamNames, subteamIds, pageable);

        List<MeetingDto> content = meetingsPage.getContent()
                .stream()
                .map(MeetingDto::new)
                .toList();

        // Add metadata
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("userId", user.getId());
        metadata.put("username", user.getUsername());
        metadata.put("totalSubteams", subteamNames.size());

        PaginatedResponse<MeetingDto> response = new PaginatedResponse<>(meetingsPage, content, metadata);

        return ResponseEntity.ok(response);
    }
    @GetMapping("/users/{identifier}/attendance-history")
    @Operation(
            summary = "Get user's attendance history",
            description = "Retrieve complete attendance records for a specific user (Admin only)",
            parameters = {
                    @Parameter(name = "identifier", description = "Username or User ID", example = "john_doe"),
                    @Parameter(name = "page", description = "Page number (0-based)", example = "0"),
                    @Parameter(name = "size", description = "Items per page", example = "10"),
                    @Parameter(name = "sort", description = "Sort field,direction", example = "timestamp,desc")
            }
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Attendance history retrieved",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = PaginatedResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "User not found"
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @RequiresAccessLevel({0, 1, 2})
    public ResponseEntity<PaginatedResponse<AttendanceHistoryDto>> getUserAttendanceHistory(
            @PathVariable String identifier,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "timestamp,desc") String sort) {

        // Find user by username or ID
        User user = findUserByIdentifier(identifier);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
        }

        // Create pagination with safe sort parameter parsing
        String[] sortParams = sort.split(",");
        Sort.Direction direction = sortParams.length > 1
                ? Sort.Direction.fromString(sortParams[1])
                : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortParams[0]));

        // Get attendance history with meeting details
        Page<Attendance> attendancePage = attendanceRepository.findByUserWithMeeting(user, pageable);

        List<AttendanceHistoryDto> content = attendancePage.getContent().stream()
                .map(att -> {
                    Meeting meeting = att.getMeeting();

                    // Skip if meeting is null (should not happen, but defensive)
                    if (meeting == null) {
                        return null;
                    }

                    // Handle null meetingType safely (should not happen after migration)
                    String meetingTypeStr = meeting.getMeetingType() != null
                            ? meeting.getMeetingType().toString()
                            : "GENERAL";

                    // Build scopedSubteams list for any subteam-scoped meeting (not GLOBAL)
                    List<AttendanceHistoryDto.ScopedSubteamInfo> scopedSubteams = null;
                    if (meeting.getScope() != null &&
                            meeting.getScope() != MeetingScope.GLOBAL &&
                            meeting.getMeetingSubteams() != null &&
                            !meeting.getMeetingSubteams().isEmpty()) {
                        scopedSubteams = meeting.getMeetingSubteams().stream()
                                .filter(ms -> ms.getSubteam() != null)
                                .map(ms -> new AttendanceHistoryDto.ScopedSubteamInfo(
                                        ms.getSubteam().getId(),
                                        ms.getSubteam().getName()
                                ))
                                .collect(Collectors.toList());
                    }

                    return new AttendanceHistoryDto(
                            att.getTimestamp(),
                            meetingTypeStr,
                            meeting.getName(),
                            meeting.getSubteam(),
                            meeting.getId(),
                            meeting.getToken(),
                            meeting.getPoints(),
                            att.getStatus() != null ? att.getStatus().name() : "UNKNOWN",
                            meeting.getStartTime(),
                            meeting.getDurationMinutes(),
                            meeting.getScope(),
                            scopedSubteams
                    );
                })
                .filter(Objects::nonNull) // Remove any null entries from mapping
                .collect(Collectors.toList());

        // Calculate total points from actual meeting data
        int totalPoints = attendancePage.getContent().stream()
                .filter(att -> att.getStatus() == AttendanceStatus.PRESENT)
                .filter(att -> att.getMeeting() != null)
                .mapToInt(att -> {
                    Integer points = att.getMeeting().getPoints();
                    return points != null ? points : 0;
                })
                .sum();

        // Add metadata
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("userId", user.getId());
        metadata.put("username", user.getUsername());
        metadata.put("realName", user.getRealName());
        metadata.put("totalPoints", totalPoints);
        metadata.put("presentCount", attendancePage.getContent().stream()
                .filter(att -> att.getStatus() == AttendanceStatus.PRESENT)
                .count());
        metadata.put("excusedCount", attendancePage.getContent().stream()
                .filter(att -> att.getStatus() == AttendanceStatus.EXCUSED)
                .count());

        PaginatedResponse<AttendanceHistoryDto> response = new PaginatedResponse<>(attendancePage, content, metadata);

        return ResponseEntity.ok(response);
    }
    /**
     * Helper method to find user by username or ID (similar to getUserProfile)
     */
    private User findUserByIdentifier(String identifier) {
        try {
            // Try to parse as Long (ID)
            Long userId = Long.parseLong(identifier);
            return userRepository.findById(userId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        } catch (NumberFormatException e) {
            // Not a number, treat as username
            return userRepository.findByUsername(identifier)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        }
    }
}