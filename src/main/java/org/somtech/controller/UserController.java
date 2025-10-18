package org.somtech.controller;

import com.google.common.util.concurrent.RateLimiter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.somtech.dto.*;
import org.somtech.model.entity.*;
import org.somtech.model.enumerated.AbsenceStatus;
import org.somtech.model.enumerated.AttendanceStatus;
import org.somtech.model.enumerated.MeetingScope;
import org.somtech.model.request.*;
import org.somtech.model.response.PaginatedResponse;
import org.somtech.repository.*;
import org.somtech.service.AccessLevelService;
import org.somtech.security.RequiresAccessLevel;
import org.somtech.service.TotpService;
import org.somtech.service.CacheService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@RestController
@Tag(
        name = "User",
        description = "User profile and attendance information"
)
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserRepository userRepository;
    private final AbsenceRequestRepository absenceRequestRepository;
    private final AttendanceRepository attendanceRepository;
    private final MeetingRepository meetingRepository;
    private final SubteamRepository subteamRepository;
    private final SubtaskRepository subtaskRepository;
    private final SubteamCoLeadRepository subteamCoLeadRepository;
    private final SubteamMemberRepository subteamMemberRepository;
    private final PasswordEncoder passwordEncoder;
    private final TotpService totpService;
    private final AccessLevelRepository accessLevelRepository;
    private final AccessLevelService accessLevelService;
    private final RateLimiter absenceRequestRateLimiter;
    private final CacheService cacheService;

    @Autowired
    public UserController(
            UserRepository userRepository,
            AbsenceRequestRepository absenceRequestRepository,
            AttendanceRepository attendanceRepository,
            MeetingRepository meetingRepository,
            SubteamRepository subteamRepository,
            SubtaskRepository subtaskRepository,
            SubteamCoLeadRepository subteamCoLeadRepository,
            SubteamMemberRepository subteamMemberRepository,
            PasswordEncoder passwordEncoder,
            TotpService totpService,
            AccessLevelRepository accessLevelRepository,
            AccessLevelService accessLevelService,
            @Qualifier("absenceRequestRateLimiter") RateLimiter absenceRequestRateLimiter,
            CacheService cacheService) {
        this.userRepository = userRepository;
        this.absenceRequestRepository = absenceRequestRepository;
        this.attendanceRepository = attendanceRepository;
        this.meetingRepository = meetingRepository;
        this.subteamRepository = subteamRepository;
        this.subtaskRepository = subtaskRepository;
        this.subteamCoLeadRepository = subteamCoLeadRepository;
        this.subteamMemberRepository = subteamMemberRepository;
        this.passwordEncoder = passwordEncoder;
        this.totpService = totpService;
        this.accessLevelRepository = accessLevelRepository;
        this.accessLevelService = accessLevelService;
        this.absenceRequestRateLimiter = absenceRequestRateLimiter;
        this.cacheService = cacheService;
    }

    @PostMapping("/me/absences")
    @Operation(
            summary = "Submit absence request",
            description = "Create new absence request for a specific meeting",
            tags = {"User"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Absence request submitted"
            ),
            @ApiResponse(responseCode = "400",
                    description = "Invalid meeting token"
            ),
            @ApiResponse(responseCode = "401",
                    description = "Unauthorized"
            ),
            @ApiResponse(responseCode = "409",
                    description = "Duplicate request"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Meeting not found"
            )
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

        AbsenceRequest savedRequest = absenceRequestRepository.save(absenceRequest);

        // Clear relevant caches
        cacheService.evictCacheEntry("userProfile", user.getId().toString());

        return new AbsenceRequestDto(savedRequest);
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
                    description = "Profile retrieved successfully"
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthenticated access"
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public UserProfileDto getCurrentUser(@AuthenticationPrincipal UserDetails userDetails) {
        String username = userDetails.getUsername();

        // Find user first to get the ID
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        // Use user ID as the canonical cache key
        String cacheKey = user.getId().toString();

        // Check if profile is in cache using the ID key
        Object cachedProfile = cacheService.getFromCache("userProfile", cacheKey);
        if (cachedProfile != null) {
            return (UserProfileDto) cachedProfile;
        }

        // If not in cache, load the full profile
        List<Attendance> attendances = attendanceRepository.findByUserIdWithMeeting(user.getId());
        List<AbsenceRequest> absenceRequests = absenceRequestRepository.findByUser(user);

        // Get subteam roles and assigned tasks
        List<Subteam> leadSubteams = subteamRepository.findByLeadId(user.getId());
        List<SubteamCoLead> coLeadSubteams = subteamCoLeadRepository.findByUserId(user.getId());
        List<SubteamMember> memberSubteams = subteamMemberRepository.findByUserId(user.getId());
        List<Subtask> assignedTasks = subtaskRepository.findAllByAssigneeId(user.getId());

        UserProfileDto profileDto = buildUserProfileDto(user, attendances, absenceRequests,
                leadSubteams, coLeadSubteams, memberSubteams, assignedTasks);

        // Store only using the canonical key (user ID)
        cacheService.putInCache("userProfile", cacheKey, profileDto);

        return profileDto;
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
                    description = "List retrieved"
            ),
            @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<PaginatedResponse<UnattendedMeetingDto>> getUnattendedMeetings(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        String username = userDetails.getUsername();

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        // Get the user's subteams
        List<Subteam> leadSubteams = subteamRepository.findByLeadId(user.getId());
        List<SubteamCoLead> coLeadSubteams = subteamCoLeadRepository.findByUserId(user.getId());
        List<SubteamMember> memberSubteams = subteamMemberRepository.findByUserId(user.getId());

        // Collect all subteam names the user is associated with
        List<String> subteamNames = new ArrayList<>();

        // Add the names of subteams the user is a lead for
        leadSubteams.forEach(s -> subteamNames.add(s.getName()));

        // Add the names of subteams the user is a co-lead for
        coLeadSubteams.forEach(cl -> subteamNames.add(cl.getSubteam().getName()));

        // Add the names of subteams the user is a member of
        memberSubteams.forEach(m -> subteamNames.add(m.getSubteam().getName()));

        // Collect subteam IDs for MULTI_SUBTEAM meetings
        List<Long> subteamIds = new ArrayList<>();
        leadSubteams.forEach(s -> subteamIds.add(s.getId()));
        coLeadSubteams.forEach(cl -> subteamIds.add(cl.getSubteam().getId()));
        memberSubteams.forEach(m -> subteamIds.add(m.getSubteam().getId()));

        Pageable pageable = PageRequest.of(page, size);

        // Use the repository method to find relevant unattended meetings
        Page<Meeting> meetingsPage = meetingRepository.findRelevantMeetingsNotAttendedByUser(
                user, subteamNames, subteamIds, pageable);

        List<UnattendedMeetingDto> content = meetingsPage.getContent()
                .stream()
                .map(UnattendedMeetingDto::new)
                .toList();

        PaginatedResponse<UnattendedMeetingDto> response = new PaginatedResponse<>(meetingsPage, content, null);

        return ResponseEntity.ok(response);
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
                    description = "Username updated successfully"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid TOTP code or TOTP not enabled"
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Invalid current password"
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Username already exists"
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

        String oldUsername = user.getUsername();
        Long userId = user.getId();

        // Update username
        user.setUsername(request.getNewUsername());
        userRepository.save(user);

        // Clear all caches related to this user - UPDATED
        cacheService.evictCacheEntry("userProfile", userId.toString());
        cacheService.evictCacheEntry("userAccessLevels", oldUsername);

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
                    description = "Password updated successfully"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid TOTP code or TOTP not enabled"
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Invalid current password"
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
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<PaginatedResponse<AttendanceHistoryDto>> getAttendanceHistory(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "timestamp,desc") String sort) {

        String username = userDetails.getUsername();

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        // Parse sorting with safety check
        String[] sortParams = sort.split(",");
        Sort.Direction direction = sortParams.length > 1
                ? Sort.Direction.fromString(sortParams[1])
                : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortParams[0]));

        Page<Attendance> attendancesPage = attendanceRepository.findByUserWithMeeting(
                user, pageable
        );

        List<AttendanceHistoryDto> content = attendancesPage.getContent().stream()
                .map(att -> {
                    Meeting meeting = att.getMeeting();

                    if (meeting == null) {
                        return null;
                    }

                    String meetingTypeStr = meeting.getMeetingType() != null
                            ? meeting.getMeetingType().toString()
                            : "GENERAL";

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
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        PaginatedResponse<AttendanceHistoryDto> response = new PaginatedResponse<>(attendancesPage, content, null);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/me/absence-requests")
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<PaginatedResponse<AbsenceRequestDto>> getAbsenceRequests(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        String username = userDetails.getUsername();

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<AbsenceRequest> requestsPage = absenceRequestRepository.findByUser(user, pageable);

        List<AbsenceRequestDto> content = requestsPage.getContent().stream()
                .map(AbsenceRequestDto::new)
                .collect(Collectors.toList());

        PaginatedResponse<AbsenceRequestDto> response = new PaginatedResponse<>(requestsPage, content, null);

        return ResponseEntity.ok(response);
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
                    description = "Not authenticated"
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<?> updateRealName(
            @Valid @RequestBody UpdateRealNameRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {

        User user = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        user.setRealName(request.getRealName());
        userRepository.save(user);

        // Clear cache entries - UPDATED
        cacheService.evictCacheEntry("userProfile", user.getId().toString());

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
                    description = "Invalid request (TOTP verification failed)"
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Invalid current password"
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Email already in use"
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

        // Clear cache entries - UPDATED
        cacheService.evictCacheEntry("userProfile", user.getId().toString());

        return ResponseEntity.ok().build();
    }

    @GetMapping("/my-access-levels")
    @RequiresAccessLevel(4)
    @Operation(summary = "Get current user access levels", description = "Retrieves access levels for the current user")
    @ApiResponse(responseCode = "200", description = "User access levels retrieved successfully")
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<List<Integer>> getCurrentUserAccessLevels(@AuthenticationPrincipal UserDetails userDetails) {
        String username = userDetails.getUsername();

        // Check cache first
        Object cachedLevels = cacheService.getFromCache("userAccessLevels", username);
        if (cachedLevels != null) {
            return ResponseEntity.ok((List<Integer>) cachedLevels);
        }

        List<Integer> accessLevels = accessLevelService.getUserAccessLevels();

        // Store in cache
        cacheService.putInCache("userAccessLevels", username, accessLevels);

        return ResponseEntity.ok(accessLevels);
    }
}