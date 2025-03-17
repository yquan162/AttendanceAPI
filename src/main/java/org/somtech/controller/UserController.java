package org.somtech.controller;

import com.google.common.util.concurrent.RateLimiter;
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
import org.somtech.dto.AbsenceRequestDto;
import org.somtech.dto.AbsenceRequestSubmissionDto;
import org.somtech.dto.UserProfileDto;
import org.somtech.dto.AttendanceHistoryDto;
import org.somtech.model.entity.*;
import org.somtech.model.enumerated.AbsenceStatus;
import org.somtech.model.enumerated.AttendanceStatus;
import org.somtech.model.request.*;
import org.somtech.model.response.PaginatedResponse;
import org.somtech.repository.*;
import org.somtech.security.AccessLevelService;
import org.somtech.security.RequiresAccessLevel;
import org.somtech.security.TotpService;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.somtech.dto.UnattendedMeetingDto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@RestController
@Tag(
        name = "User",
        description = "User profile and attendance information"
)
@RequestMapping("/api/users")
public class UserController {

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
    private PasswordEncoder passwordEncoder;

    @Autowired
    private TotpService totpService;

    @Autowired
    private AccessLevelRepository accessLevelRepository;

    @Autowired
    private AccessLevelService accessLevelService;

    @Autowired
    @Qualifier("absenceRequestRateLimiter")
    private RateLimiter absenceRequestRateLimiter;

    @PostMapping("/me/absences")
    @Operation(
            summary = "Submit absence request",
            description = "Create new absence request for a specific meeting",
            tags = {"User"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Absence request submitted",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = AbsenceRequestDto.class),
                            examples = @ExampleObject(
                                    value = """
                {
                    "id": 1,
                    "meetingToken": "550e8400-e29b",
                    "reason": "Family emergency",
                    "status": "PENDING"
                }"""
                            )
                    )
            ),
            @ApiResponse(responseCode = "400",
                    description = "Invalid meeting token",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Invalid meeting token\", \"message\": null}"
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
            @ApiResponse(responseCode = "409",
                    description = "Duplicate request",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Duplicate request\", \"message\": null}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Meeting not found",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Not Found\", \"message\": \"Meeting not found\"}"
                            )
                    )
            )
    })
    @Caching(evict = {
            @CacheEvict(value = "userAbsences", key = "#userDetails.username"),
            @CacheEvict(value = "pendingAbsences", allEntries = true)
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public AbsenceRequestDto submitAbsenceRequest(
            @RequestBody AbsenceRequestSubmissionDto submission,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        absenceRequestRateLimiter.acquire();
        boolean result = absenceRequestRateLimiter.tryAcquire(1, 50, TimeUnit.MILLISECONDS);
        if (!result) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
        }
        // Find the user
        User user = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        // Find the meeting
        Meeting meeting = meetingRepository.findByToken(submission.getMeetingToken())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Meeting not found"));

        // Check for existing absence request
        if (absenceRequestRepository.existsByUserAndMeeting(user, meeting)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Absence request already exists");
        }

        // Create and save new absence request
        AbsenceRequest absenceRequest = new AbsenceRequest();
        absenceRequest.setUser(user);
        absenceRequest.setMeeting(meeting);
        absenceRequest.setReason(submission.getReason());

        return new AbsenceRequestDto(absenceRequestRepository.save(absenceRequest));
    }
    @GetMapping("/me")
    @Operation(
            summary = "Get current user profile",
            description = "Retrieve authenticated user details with attendance history",
            tags = {"User"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Profile retrieved successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = UserProfileDto.class),
                            examples = @ExampleObject(
                                    value = """
                {
                    "id": 1,
                    "username": "johndoe",
                    "role": "ROLE_USER",
                    "attendanceHistory": [
                        {
                            "timestamp": "2023-07-20T14:30:00",
                            "meetingType": "GENERAL",
                            "points": 2,
                            "status": "PRESENT"
                        }
                    ],
                    "totalPoints": 15
                }"""
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthenticated access",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Unauthorized\", \"message\": \"Full authentication required\"}"
                            )
                    )
            )
    })
    @Cacheable(value = "userProfile", key = "#userDetails.username")
    @SecurityRequirement(name = "Bearer Authentication")
    public UserProfileDto getCurrentUser(
            @AuthenticationPrincipal UserDetails userDetails) {

        User user = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        List<Attendance> attendances = attendanceRepository.findByUserIdWithMeeting(user.getId());
        List<AbsenceRequest> absenceRequests = absenceRequestRepository.findByUser(user);

        // New: Get subteam roles and assigned tasks
        List<Subteam> leadSubteams = subteamRepository.findByLeadId(user.getId());
        List<SubteamCoLead> coLeadSubteams = subteamCoLeadRepository.findByUserId(user.getId());
        List<SubteamMember> memberSubteams = subteamMemberRepository.findByUserId(user.getId());
        List<Subtask> assignedTasks = subtaskRepository.findAllByAssigneeId(user.getId());

        return buildUserProfileDto(user, attendances, absenceRequests,
                leadSubteams, coLeadSubteams, memberSubteams, assignedTasks);
    }

    @GetMapping("/me/unattended-meetings")
    @Operation(
            summary = "List unattended meetings",
            description = "Retrieve meetings the user hasn't attended",
            tags = {"User"},
            parameters = {
                    @Parameter(name = "page", description = "Page number (0-based)", example = "0"),
                    @Parameter(name = "size", description = "Items per page", example = "10")
            }
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "List retrieved",
                    content = @Content(
                            mediaType = "application/json",
                            array = @ArraySchema(schema = @Schema(implementation = UnattendedMeetingDto.class)),
                            examples = @ExampleObject(
                                    value = "[{\"id\":5,\"name\":\"Safety Training\",\"meetingType\":\"GENERAL\",\"createdAt\":\"2023-07-25T09:00:00\"}]"
                            )
                    )
            ),
            @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    @Cacheable(value = "unattendedMeetings", key = "#userDetails.username")
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<PaginatedResponse<UnattendedMeetingDto>> getUnattendedMeetings(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        User user = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        Pageable pageable = PageRequest.of(page, size);
        Page<Meeting> meetingsPage = meetingRepository.findMeetingsNotAttendedByUser(user, pageable);

        List<UnattendedMeetingDto> content = meetingsPage.getContent()
                .stream()
                .map(UnattendedMeetingDto::new)
                .toList();

        return ResponseEntity.ok(new PaginatedResponse<>(meetingsPage, content, null));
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
    @PutMapping("/me/username")
    @Operation(
            summary = "Change username",
            description = "Change the current user's username. Requires TOTP code and current password.",
            tags = {"User"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Username updated successfully",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(value = "{}")
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid TOTP code or TOTP not enabled",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Bad Request\", \"message\": \"TOTP is not enabled\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Invalid current password",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Unauthorized\", \"message\": \"Current password is incorrect\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Username already exists",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Conflict\", \"message\": \"Username already exists\"}"
                            )
                    )
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<?> changeUsername(
            @RequestBody @Valid ChangeUsernameRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {

        User user = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        // Check if TOTP is enabled
        if (user.getTotpSecret() == null || !user.isTotpEnabled()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "TOTP is not enabled for this account");
        }

        // Validate TOTP code
        if (!totpService.validateCode(user.getTotpSecret(), request.getTotpCode())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid TOTP code");
        }

        // Verify current password
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Current password is incorrect");
        }

        // Check if new username is available
        if (userRepository.existsByUsername(request.getNewUsername())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already exists");
        }

        // Update username
        user.setUsername(request.getNewUsername());
        userRepository.save(user);

        return ResponseEntity.ok().build();
    }
    @PutMapping("/me/password")
    @Operation(
            summary = "Change password",
            description = "Change the current user's password. Requires TOTP code and current password.",
            tags = {"User"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Password updated successfully",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(value = "{}")
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid TOTP code or TOTP not enabled",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Bad Request\", \"message\": \"TOTP is not enabled\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Invalid current password",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Unauthorized\", \"message\": \"Current password is incorrect\"}"
                            )
                    )
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<?> changePassword(
            @RequestBody @Valid ChangePasswordRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {

        User user = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        // Check if TOTP is enabled
        if (user.getTotpSecret() == null || !user.isTotpEnabled()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "TOTP is not enabled for this account");
        }

        // Validate TOTP code
        if (!totpService.validateCode(user.getTotpSecret(), request.getTotpCode())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid TOTP code");
        }

        // Verify current password
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Current password is incorrect");
        }

        // Update password
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        return ResponseEntity.ok().build();
    }

    @GetMapping("/me/attendance-history")
    @Cacheable(value = "userAttendance", key = "{#userDetails.username, #page, #size}")
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<PaginatedResponse<AttendanceHistoryDto>> getAttendanceHistory(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "timestamp,desc") String sort) {

        User user = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        // Parse sorting
        String[] sortParams = sort.split(",");
        Sort.Direction direction = Sort.Direction.fromString(sortParams[1]);
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortParams[0]));

        Page<Attendance> attendancesPage = attendanceRepository.findByUserWithMeeting(
                user, pageable
        );

        List<AttendanceHistoryDto> content = attendancesPage.getContent().stream()
                .map(att -> new AttendanceHistoryDto(
                        att.getTimestamp(),
                        att.getMeeting().getMeetingType().toString(),
                        att.getMeeting().getName(),
                        att.getMeeting().getSubteam(),
                        att.getMeeting().getId(),
                        att.getMeeting().getToken(),
                        att.getMeeting().getPoints(),  // Changed from calculatePoints() to direct field access
                        att.getStatus().name()
                ))
                .collect(Collectors.toList());

        return ResponseEntity.ok(new PaginatedResponse<>(attendancesPage, content, null));
    }
    @GetMapping("/me/absence-requests")
    @Cacheable(value = "userAbsences", key = "#userDetails.username")
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<PaginatedResponse<AbsenceRequestDto>> getAbsenceRequests(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        User user = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<AbsenceRequest> requestsPage = absenceRequestRepository.findByUser(user, pageable);

        List<AbsenceRequestDto> content = requestsPage.getContent().stream()
                .map(AbsenceRequestDto::new)
                .collect(Collectors.toList());

        return ResponseEntity.ok(new PaginatedResponse<>(requestsPage, content, null));
    }
    @PutMapping("/me/real-name")
    @Operation(
            summary = "Update real name",
            description = "Update the authenticated user's real name"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Real name updated successfully"
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Not authenticated",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Unauthorized\", \"message\": \"Full authentication is required\"}"
                            )
                    )
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @CacheEvict(value = "userProfile", key = "#userDetails.username")
    public ResponseEntity<?> updateRealName(
            @Valid @RequestBody UpdateRealNameRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {

        User user = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        user.setRealName(request.getRealName());
        userRepository.save(user);

        return ResponseEntity.ok().build();
    }
    @PutMapping("/me/email")
    @Operation(
            summary = "Update email address",
            description = "Update the authenticated user's email address. Requires current password and TOTP verification."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Email updated successfully"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid request (TOTP verification failed)",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Bad Request\", \"message\": \"Invalid TOTP code\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Invalid current password",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Unauthorized\", \"message\": \"Current password is incorrect\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Email already in use",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Conflict\", \"message\": \"Email already exists\"}"
                            )
                    )
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<?> updateEmail(
            @Valid @RequestBody UpdateEmailRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {

        User user = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        // Check if user has TOTP enabled
        if (!user.isTotpEnabled()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "TOTP must be enabled to change email"
            );
        }

        // Verify TOTP code
        if (!totpService.validateCode(user.getTotpSecret(), request.getTotpCode())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid TOTP code"
            );
        }

        // Verify current password
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Current password is incorrect"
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

    @GetMapping("/my-access-levels")
    @RequiresAccessLevel(4)
    @Operation(summary = "Get current user access levels", description = "Retrieves access levels for the current user")
    @ApiResponse(responseCode = "200", description = "User access levels retrieved successfully")
    @Cacheable(value = "userAccessLevels",
            key = "#userDetails.username",
            condition = "#userDetails != null")
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<List<Integer>> getCurrentUserAccessLevels() {
        return ResponseEntity.ok(accessLevelService.getUserAccessLevels());
    }
}