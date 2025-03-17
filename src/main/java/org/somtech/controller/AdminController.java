package org.somtech.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.somtech.dto.*;
import org.somtech.model.entity.*;
import org.somtech.model.enumerated.AbsenceStatus;
import org.somtech.model.enumerated.AttendanceStatus;
import org.somtech.model.request.*;
import org.somtech.model.response.PaginatedResponse;
import org.somtech.repository.*;
import org.somtech.security.RequiresAccessLevel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin")
@Tag(
        name = "Admin",
        description = "User management operations (Admin only)"
)
@RequiresAccessLevel({0, 1})
public class AdminController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AbsenceRequestRepository absenceRequestRepository;

    @Autowired
    private AttendanceRepository attendanceRepository;

    @Autowired
    private MeetingRepository meetingRepository;

    @Autowired
    private SubteamRepository subteamRepository;

    @Autowired
    private SubtaskRepository subtaskRepository;

    @Autowired
    private SubteamCoLeadRepository subteamCoLeadRepository;

    @Autowired
    private SubteamMemberRepository subteamMemberRepository;

    @Autowired
    private final PasswordEncoder passwordEncoder;

    @Autowired
    public AdminController(
            UserRepository userRepository,
            AbsenceRequestRepository absenceRequestRepository,
            AttendanceRepository attendanceRepository,
            PasswordEncoder passwordEncoder  // Add this parameter
    ) {
        this.userRepository = userRepository;
        this.absenceRequestRepository = absenceRequestRepository;
        this.attendanceRepository = attendanceRepository;
        this.passwordEncoder = passwordEncoder;  // Initialize here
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
                            schema = @Schema(implementation = PaginatedResponse.class),
                            examples = @ExampleObject(
                                    value = """
                {
                    "content": [
                        {
                            "id": 1,
                            "username": "john_doe",
                            "role": "ROLE_USER",
                            "realName": "John Doe",
                            "email": "john@example.com"
                        }
                    ],
                    "currentPage": 0,
                    "pageSize": 10,
                    "totalItems": 100,
                    "totalPages": 10
                }"""
                            )
                    )
            ),
            @ApiResponse(responseCode = "401",
                    description = "Unauthorized",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Unauthorized\", \"message\": null}"
                            )
                    )
            ),
            @ApiResponse(responseCode = "403",
                    description = "Insufficient privileges",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Insufficient privileges\", \"message\": null}"
                            )
                    )
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @GetMapping("/users")
    @RequiresAccessLevel({0, 1, 2})
    @Cacheable(value = "userList", key = "{#page, #size, #sort}")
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

        return ResponseEntity.ok(new PaginatedResponse<>(usersPage, content, null));
    }


    @Operation(
            summary = "Delete user",
            description = "Permanently remove a user from the system"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User deleted"),
            @ApiResponse(responseCode = "401",
                    description = "Unauthorized",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Unauthorized\", \"message\": null}"
                            )
                    )
            ),
            @ApiResponse(responseCode = "403",
                    description = "Insufficient privileges",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Insufficient privileges\", \"message\": null}"
                            )
                    )
            ),
            @ApiResponse(responseCode = "404",
                    description = "User not found",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"User not found\", \"message\": \"User not found\"}" // Added message
                            )
                    )
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @DeleteMapping("/users/{id}")
    public ResponseEntity<?> deleteUser(@PathVariable Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        if (user.getRole().equals("ROLE_SYSADMIN")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot delete sysadmin user");
        }
        if (user.getId() == 2) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot delete original admin user");
        }

        userRepository.delete(user);
        return ResponseEntity.ok().build();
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
                    description = "Role updated successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = UserDto.class),
                            examples = @ExampleObject(
                                    value = "{\"id\": 1, \"username\": \"admin\", \"role\": \"ROLE_ADMIN\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid role specified",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Bad Request\", \"message\": \"Invalid role. Valid values: USER, ADMIN\"}" // Fixed message
                            )
                    )
            ),
            @ApiResponse(responseCode = "404",
                    description = "User not found",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"User not found\", \"message\": \"User not found\"}" // Added message
                            )
                    )
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @Caching(evict = {
            @CacheEvict(value = "userProfile", key = "#id"), // Evict by ID
            @CacheEvict(value = "userProfile", key = "#result.body.username"), // Evict by username
            @CacheEvict(value = "userList", allEntries = true) // Clear all user list entries
    })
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
        if (!List.of("USER", "ADMIN", "LEAD").contains(newRole)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid role. Valid values: USER, ADMIN, LEAD"
            );
        }
        return userRepository.findById(id)
                .map(user -> {
                    // Ensure the role string starts with "ROLE_"
                    user.setRole(newRole.startsWith("ROLE_") ? newRole : "ROLE_" + newRole);
                    User updatedUser = userRepository.save(user);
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
                    description = "Pending requests with user details",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = """
                                    {
                                      "content": [
                                        {
                                          "id": 1,
                                          "meetingId": 5,
                                          "meetingToken": "550e8400-e29b-41d4",
                                          "meetingType": "GENERAL",
                                          "meetingName": "Weekly Team Meeting",
                                          "reason": "Medical appointment",
                                          "status": "PENDING",
                                          "createdAt": "2024-02-28T10:15:30",
                                          "userId": 42,
                                          "username": "john.doe",
                                          "userRealName": "John Doe",
                                          "userEmail": "john.doe@example.com"
                                        }
                                      ],
                                      "currentPage": 0,
                                      "pageSize": 10,
                                      "totalItems": 1,
                                      "totalPages": 1
                                    }"""
                            )
                    )
            )
    })
    @Cacheable(value = "pendingAbsences", key = "{#page, #size}")
    public ResponseEntity<PaginatedResponse<AbsenceRequestDto>> getPendingAbsenceRequests(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Pageable pageable = PageRequest.of(page, size);
        Page<AbsenceRequest> requestsPage = absenceRequestRepository.findByStatus(AbsenceStatus.PENDING, pageable);

        List<AbsenceRequestDto> content = requestsPage.getContent()
                .stream()
                .map(AbsenceRequestDto::new)
                .toList();

        return ResponseEntity.ok(new PaginatedResponse<>(requestsPage, content, null));
    }

    @PutMapping("/absences/{id}")
    @Operation(
            summary = "Process absence request",
            description = "Approve/deny absence requests with full user context",
            tags = {"Admin"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Request updated",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = """
                                    {
                                        "id": 1,
                                        "status": "APPROVED",
                                        "adminComment": "Approved for medical reasons",
                                        "userId": 42,
                                        "username": "john.doe",
                                        "userRealName": "John Doe",
                                        "userEmail": "john.doe@example.com"
                                    }"""
                            )
                    )
            )
    })
    @CacheEvict(value = "pendingAbsences", allEntries = true)
    public ResponseEntity<AbsenceRequestDto> reviewAbsenceRequest(
            @PathVariable Long id,
            @RequestBody AbsenceRequestResponseDto response) {

        AbsenceRequest absenceRequest = absenceRequestRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Absence request not found"));

        try {
            AbsenceStatus status = AbsenceStatus.valueOf(response.getStatus().toUpperCase());
            absenceRequest.setStatus(status);
            absenceRequest.setAdminComment(response.getAdminComment());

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

        return ResponseEntity.ok(new PaginatedResponse<>(absencePage, content, null));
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
                    description = "Username updated",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = UserDto.class),
                            examples = @ExampleObject(
                                    value = "{\"id\":1,\"username\":\"new_username\",\"role\":\"USER\"}"
                            )
                    )
            ),
            @ApiResponse(responseCode = "409", description = "Username exists")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @Caching(evict = {
            @CacheEvict(value = "userProfile", key = "#id"),
            @CacheEvict(value = "userList", allEntries = true)
    })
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
                    user.setUsername(request.getNewUsername());
                    User updatedUser = userRepository.save(user);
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
                    description = "User not found",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"User not found\", \"message\": null}"
                            )
                    )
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
    @CacheEvict(value = "userProfile", key = "#id")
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

        return ResponseEntity.ok().build();
    }
    @PutMapping("/users/{id}/real-name")
    @Operation(
            summary = "Update user real name",
            description = "Update any user's real name (Admin only)",
            tags = {"Admin"}
    )
    @SecurityRequirement(name = "Bearer Authentication")
    @CacheEvict(value = "userProfile", key = "#id")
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
                    description = "User/meeting not found or no attendance record",
                    content = @Content(
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Not Found\", \"message\": \"User/Meeting not found or attendance record missing\"}"
                            )
                    )
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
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
                    description = "Attendance created successfully",
                    content = @Content(
                            schema = @Schema(implementation = AttendanceDto.class),
                            examples = @ExampleObject(
                                    value = """
                {
                    "userId": 5,
                    "username": "john_doe",
                    "timestamp": "2023-07-30T14:30:00",
                    "status": "PRESENT"
                }"""
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Attendance already exists",
                    content = @Content(
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Attendance record already exists\"}"
                            )
                    )
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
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
        attendance.setTimestamp(LocalDateTime.now());
        attendance.setStatus(AttendanceStatus.PRESENT);
        Attendance savedAttendance = attendanceRepository.save(attendance);

        // Clean up any approved absence requests
        absenceRequestRepository.findByUserAndMeeting(user, meeting)
                .ifPresent(ar -> {
                    if (ar.getStatus() == AbsenceStatus.APPROVED) {
                        absenceRequestRepository.delete(ar);
                    }
                });

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new AttendanceDto(
                        savedAttendance.getUser().getId(),
                        savedAttendance.getUser().getUsername(),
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
                    description = "User profile retrieved",
                    content = @Content(schema = @Schema(implementation = UserProfileDto.class))
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "User not found",
                    content = @Content(
                            examples = @ExampleObject(value = "{\"error\": \"User not found\"}")
                    )
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @Cacheable(value = "userProfile", key = "#identifier")
    public ResponseEntity<UserProfileDto> getUserProfile(
            @PathVariable String identifier) {

        User user = userRepository.findByUsername(identifier)
                .or(() -> {
                    try {
                        Long id = Long.parseLong(identifier);
                        return userRepository.findById(id);
                    } catch (NumberFormatException e) {
                        return Optional.empty();
                    }
                })
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        List<Attendance> attendances = attendanceRepository.findByUserIdWithMeeting(user.getId());
        List<AbsenceRequest> absenceRequests = absenceRequestRepository.findByUser(user);

        // New: Get subteam roles and assigned tasks
        List<Subteam> leadSubteams = subteamRepository.findByLeadId(user.getId());
        List<SubteamCoLead> coLeadSubteams = subteamCoLeadRepository.findByUserId(user.getId());
        List<SubteamMember> memberSubteams = subteamMemberRepository.findByUserId(user.getId());
        List<Subtask> assignedTasks = subtaskRepository.findAllByAssigneeId(user.getId());

        return ResponseEntity.ok(buildUserProfileDto(user, attendances, absenceRequests,
                leadSubteams, coLeadSubteams, memberSubteams, assignedTasks));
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
}
