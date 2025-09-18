package org.somtech.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.somtech.dto.AttendanceDto;
import org.somtech.dto.MeetingDto;
import org.somtech.model.entity.Attendance;
import org.somtech.model.entity.Meeting;
import org.somtech.model.entity.MeetingSubteam;
import org.somtech.model.entity.Subteam;
import org.somtech.model.enumerated.MeetingScope;
import org.somtech.model.enumerated.MeetingType;
import org.somtech.model.request.MeetingRequest;
import org.somtech.model.request.MeetingStatusRequest;
import org.somtech.model.response.MeetingResponse;
import org.somtech.model.response.PaginatedResponse;
import org.somtech.repository.*;
import org.somtech.security.RequiresAccessLevel;
import org.somtech.service.CacheService;
import org.somtech.util.QrCodeGenerator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@Tag(
        name = "Meeting",
        description = "Meeting management operations (Admin only)"
)
@RequestMapping("/api/v1/admin")
@RequiresAccessLevel({0, 1, 2})
public class MeetingController {
    private static final Logger log = LoggerFactory.getLogger(MeetingController.class);

    private final MeetingRepository meetingRepository;
    private final AttendanceRepository attendanceRepository;
    private final SubteamRepository subteamRepository;
    private final MeetingSubteamRepository meetingSubteamRepository;
    private final CacheService cacheService;
    private final AbsenceRequestRepository absenceRequestRepository;
    private final UserRepository userRepository;

    @Autowired
    public MeetingController(
            MeetingRepository meetingRepository,
            AttendanceRepository attendanceRepository,
            SubteamRepository subteamRepository,
            MeetingSubteamRepository meetingSubteamRepository,
            CacheService cacheService,
            AbsenceRequestRepository absenceRequestRepository,
            UserRepository userRepository) {
        this.meetingRepository = meetingRepository;
        this.attendanceRepository = attendanceRepository;
        this.subteamRepository = subteamRepository;
        this.meetingSubteamRepository = meetingSubteamRepository;
        this.cacheService = cacheService;
        this.absenceRequestRepository = absenceRequestRepository;
        this.userRepository = userRepository;
    }

    @PostMapping("/meetings")
    @Operation(
            summary = "Create new meeting",
            description = "Create meeting with either predefined type or custom type, with global or subteam scope",
            tags = {"Meeting"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Meeting created successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = MeetingResponse.class),
                            examples = @ExampleObject(
                                    value = """
                                    {
                                        "meetingId": 5,
                                        "token": "550e8400-e29b-41d4-a716-446655440000",
                                        "qrCodeImage": "iVBORw0KGgoAAAANSUhEUgAAA...",
                                        "name": "Team Workshop",
                                        "type": "CUSTOM",
                                        "customType": "Hackathon",
                                        "customCategory": "Special Events",
                                        "points": 3,
                                        "scope": "SUBTEAM",
                                        "subteams": [
                                            {
                                                "id": 1,
                                                "name": "SOFTWARE"
                                            }
                                        ],
                                        "startTime": "2024-02-25T14:30:00",
                                        "durationMinutes": 90
                                    }"""
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid request parameters",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = """
                                    {
                                        "timestamp": "2024-02-25T14:35:22Z",
                                        "status": 400,
                                        "error": "Bad Request",
                                        "message": "Subteam required for SUBTEAM scope meetings",
                                        "path": "/api/admin/meetings"
                                    }"""
                            )
                    )
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<MeetingResponse> createMeeting(@Valid @RequestBody MeetingRequest request) {
        log.info("Creating meeting with request: {}", request);

        Meeting meeting = new Meeting();
        meeting.setName(request.getName());
        meeting.setCustomTypeName(request.getCustomTypeName());
        meeting.setCustomCategory(request.getCustomCategory());
        meeting.setStartTime(request.getStartTime());
        meeting.setDurationMinutes(request.getDurationMinutes());

        MeetingType meetingType = MeetingType.fromString(request.getMeetingType());
        meeting.setMeetingType(meetingType);

        // Set the meeting scope
        if (request.getScope() != null) {
            meeting.setScope(request.getScope());
        }

        // Handle meeting type-specific logic
        switch (meetingType) {
            case GENERAL:
                meeting.setPoints(2);
                break;

            case SUBTEAM:
                meeting.setPoints(1);
                break;

            case TEAM_GENERAL:
                meeting.setPoints(1);
                break;

            case CUSTOM:
                // Use custom points if provided, otherwise default to 1
                if (request.getPoints() != null) {
                    if (request.getPoints() < 0) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                                "Points must be positive");
                    }
                    meeting.setPoints(request.getPoints());
                } else {
                    meeting.setPoints(1);
                }
                break;
        }

        // Validate scope requirements
        if (meeting.getScope() == MeetingScope.SUBTEAM || meeting.getScope() == MeetingScope.MULTI_SUBTEAM) {
            if (request.getSubteamIds() == null || request.getSubteamIds().isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "At least one subteam ID is required for SUBTEAM or MULTI_SUBTEAM scope meetings");
            }

            // For SUBTEAM scope, we still need to set the subteam field for backward compatibility
            if (meeting.getScope() == MeetingScope.SUBTEAM) {
                if (request.getSubteamIds().size() > 1) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Only one subteam ID should be provided for SUBTEAM scope meetings");
                }

                Long subteamId = request.getSubteamIds().get(0);
                Subteam subteam = subteamRepository.findById(subteamId)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                                "Subteam with ID " + subteamId + " not found"));

                // Set the subteam name for backward compatibility
                meeting.setSubteam(subteam.getName());
            }
        }

        // Generate token and QR code
        String token = UUID.randomUUID().toString();
        meeting.setToken(token);
        meeting.setActive(true);
        meeting.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));

        // Save the meeting
        Meeting savedMeeting = meetingRepository.save(meeting);
        log.info("Meeting saved with ID: {}", savedMeeting.getId());

        // Create subteam associations for both SUBTEAM and MULTI_SUBTEAM scopes
        List<MeetingResponse.SubteamInfo> subteamInfos = new ArrayList<>();
        if ((meeting.getScope() == MeetingScope.SUBTEAM || meeting.getScope() == MeetingScope.MULTI_SUBTEAM)
                && request.getSubteamIds() != null) {

            for (Long subteamId : request.getSubteamIds()) {
                Subteam subteam = subteamRepository.findById(subteamId)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                                "Subteam with ID " + subteamId + " not found"));

                // Create the association in the junction table
                MeetingSubteam meetingSubteam = new MeetingSubteam();
                meetingSubteam.setMeeting(savedMeeting);
                meetingSubteam.setSubteam(subteam);
                meetingSubteamRepository.save(meetingSubteam);
                log.info("Created association with subteam ID: {} ({})", subteam.getId(), subteam.getName());

                subteamInfos.add(new MeetingResponse.SubteamInfo(subteam.getId(), subteam.getName()));
            }
        }

        try {
            String qrData = "https://somtech.mx/api/attendance/scan/" + meeting.getToken();
            String qrCodeImage = QrCodeGenerator.generateQRCodeImage(qrData, 250, 250);

            // Generate QR code bytes for caching
            byte[] qrCodeBytes = QrCodeGenerator.generateQRCodeImageBytes(qrData, 250, 250);

            // Store QR code in cache using token as key
            cacheService.putInCache("meetingQrCode", token, qrCodeBytes);

            MeetingResponse response = new MeetingResponse(
                    savedMeeting.getId(),
                    token,
                    qrCodeImage,
                    savedMeeting.getName(),
                    meetingType.toString(),
                    savedMeeting.getCustomTypeName(),
                    savedMeeting.getCustomCategory(),
                    savedMeeting.getPoints(),
                    savedMeeting.getScope(),
                    subteamInfos.isEmpty() ? null : subteamInfos,
                    savedMeeting.getStartTime(),
                    savedMeeting.getDurationMinutes()
            );

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error generating QR code: ", e);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Something went wrong while making the QR code");
        }
    }

    @GetMapping("/meetings")
    @Operation(
            summary = "List all meetings",
            description = "Retrieve paginated meeting list",
            tags = {"Meeting"},
            parameters = {
                    @Parameter(name = "page", description = "Page number (0-based)", example = "0"),
                    @Parameter(name = "size", description = "Items per page", example = "10"),
                    @Parameter(name = "sort", description = "Sort field,direction", example = "createdAt,desc")
            }
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Meetings retrieved",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = PaginatedResponse.class)
                    )
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<PaginatedResponse<MeetingDto>> getAllMeetings(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt,desc") String sort) {

        String[] sortParams = sort.split(",");
        Sort.Direction direction = Sort.Direction.fromString(sortParams[1]);
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortParams[0]));

        Page<Meeting> meetingsPage = meetingRepository.findAll(pageable);

        List<MeetingDto> content = meetingsPage.getContent()
                .stream()
                .map(MeetingDto::new)
                .toList();

        return ResponseEntity.ok(new PaginatedResponse<>(meetingsPage, content, null));
    }

    @GetMapping("/meetings/{token}")
    @Operation(
            summary = "Get meeting details",
            description = "Retrieve attendance records and metadata for a specific meeting, including all members who should have attended"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Meeting details retrieved successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = PaginatedResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Meeting not found"
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<PaginatedResponse<AttendanceDto>> getMeetingByToken(
            @Parameter(
                    description = "Unique meeting token from QR code",
                    example = "550e8400-e29b-41d4-a716-446655440000"
            )
            @PathVariable String token,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        return meetingRepository.findByToken(token)
                .map(meeting -> {
                    // Create meeting metadata
                    Map<String, Object> metadata = new HashMap<>();
                    metadata.put("meetingId", meeting.getId());
                    metadata.put("meetingName", meeting.getName());
                    metadata.put("qrCodeImage", generateQrCode(meeting.getToken()));
                    metadata.put("scope", meeting.getScope());

                    // Add subteam information for MULTI_SUBTEAM meetings
                    if (meeting.getScope() == MeetingScope.MULTI_SUBTEAM) {
                        List<Map<String, Object>> subteams = meetingSubteamRepository.findByMeetingId(meeting.getId())
                                .stream()
                                .map(ms -> {
                                    Map<String, Object> subteamMap = new HashMap<>();
                                    subteamMap.put("id", ms.getSubteam().getId());
                                    subteamMap.put("name", ms.getSubteam().getName());
                                    return subteamMap;
                                })
                                .collect(Collectors.toList());
                        metadata.put("subteams", subteams);
                    }

                    // Get all users who should have attended this meeting based on scope
                    List<org.somtech.model.entity.User> expectedUsers = getUsersForMeetingScope(meeting);

                    // Get actual attendance records
                    Map<Long, Attendance> attendanceMap = attendanceRepository.findByMeetingIdWithUser(meeting.getId())
                            .stream()
                            .collect(Collectors.toMap(
                                    a -> a.getUser().getId(),
                                    a -> a
                            ));

                    // Create complete attendance list (present, excused, and absent)
                    List<AttendanceDto> allAttendanceRecords = expectedUsers.stream()
                            .map(user -> {
                                Attendance attendance = attendanceMap.get(user.getId());
                                if (attendance != null) {
                                    // User has an attendance record (present or excused)
                                    return new AttendanceDto(
                                            user.getId(),
                                            user.getUsername(),
                                            user.getRealName(),
                                            attendance.getTimestamp(),
                                            attendance.getStatus().name()
                                    );
                                } else {
                                    // User is absent - no attendance record
                                    return new AttendanceDto(
                                            user.getId(),
                                            user.getUsername(),
                                            user.getRealName(),
                                            null, // No timestamp for absent users
                                            "ABSENT"
                                    );
                                }
                            })
                            .collect(Collectors.toList());

                    // Apply pagination manually since we're working with a combined list
                    int totalElements = allAttendanceRecords.size();
                    int fromIndex = page * size;
                    int toIndex = Math.min(fromIndex + size, totalElements);

                    List<AttendanceDto> paginatedContent = allAttendanceRecords.subList(fromIndex, toIndex);

                    // Create custom paginated response
                    PaginatedResponse<AttendanceDto> response = new PaginatedResponse<>(
                            paginatedContent,
                            page,
                            size,
                            totalElements,
                            (int) Math.ceil((double) totalElements / size),
                            metadata
                    );

                    return ResponseEntity.ok(response);
                })
                .orElse(ResponseEntity.notFound().build());
    }
    /**
     * Get all users who should attend a meeting based on its scope
     */
    private List<org.somtech.model.entity.User> getUsersForMeetingScope(Meeting meeting) {
        switch (meeting.getScope()) {
            case GLOBAL:
                // All users should attend global meetings
                return userRepository.findAll();

            case SUBTEAM:
                // Users from the single subteam
                if (meeting.getSubteam() != null) {
                    // You'll need to add this method to UserRepository
                    return userRepository.findBySubteamName(meeting.getSubteam());
                } else {
                    // Fallback: try to get from MeetingSubteam associations
                    List<MeetingSubteam> associations = meetingSubteamRepository.findByMeetingId(meeting.getId());
                    if (!associations.isEmpty()) {
                        return userRepository.findBySubteamId(associations.get(0).getSubteam().getId());
                    }
                }
                return new ArrayList<>();

            case MULTI_SUBTEAM:
                // Users from all associated subteams
                List<MeetingSubteam> associations = meetingSubteamRepository.findByMeetingId(meeting.getId());
                List<Long> subteamIds = associations.stream()
                        .map(ms -> ms.getSubteam().getId())
                        .collect(Collectors.toList());

                if (!subteamIds.isEmpty()) {
                    return userRepository.findBySubteamIds(subteamIds);
                }
                return new ArrayList<>();

            default:
                log.warn("Unknown meeting scope: {}", meeting.getScope());
                return new ArrayList<>();
        }
    }
    private String generateQrCode(String token) {
        try {
            return QrCodeGenerator.generateQRCodeImage(
                    "https://somtech.mx/api/attendance/scan/" + token,
                    256,
                    256
            );
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to generate QR code");
        }
    }

    @PutMapping("/meetings/{token}/status")
    @Operation(
            summary = "Toggle meeting activity",
            description = "Activate/deactivate a meeting",
            tags = {"Meeting"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Status updated",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = MeetingDto.class),
                            examples = @ExampleObject(
                                    value = "{\"id\":5,\"name\":\"Workshop\",\"active\":false}"
                            )
                    )
            ),
            @ApiResponse(responseCode = "404", description = "Meeting not found")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<MeetingDto> updateMeetingStatus(
            @PathVariable String token,
            @RequestBody MeetingStatusRequest statusRequest) {
        return meetingRepository.findByToken(token)
                .map(meeting -> {
                    meeting.setActive(statusRequest.isActive());
                    Meeting updatedMeeting = meetingRepository.save(meeting);

                    return ResponseEntity.ok(new MeetingDto(updatedMeeting));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping(value = "/meetings/{token}/qr", produces = MediaType.IMAGE_PNG_VALUE)
    @Operation(
            summary = "Get meeting QR code as PNG",
            description = "Retrieve the QR code for a meeting as a PNG image"
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "QR code image",
                    content = @Content(mediaType = "image/png")
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Meeting not found"
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<byte[]> getMeetingQRCode(@PathVariable String token) {
        // Check cache first
        Object cachedQr = cacheService.getFromCache("meetingQrCode", token);
        if (cachedQr != null) {
            return ResponseEntity.ok()
                    .contentType(MediaType.IMAGE_PNG)
                    .body((byte[]) cachedQr);
        }

        // If not in cache, generate and store
        return meetingRepository.findByToken(token)
                .map(meeting -> {
                    try {
                        String qrData = "https://somtech.mx/api/attendance/scan/" + meeting.getToken();
                        byte[] qrCodeBytes = QrCodeGenerator.generateQRCodeImageBytes(qrData, 256, 256);

                        // Store in cache with token as key
                        cacheService.putInCache("meetingQrCode", token, qrCodeBytes);

                        return ResponseEntity.ok()
                                .contentType(MediaType.IMAGE_PNG)
                                .body(qrCodeBytes);
                    } catch (Exception e) {
                        throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                                "Failed to generate QR code");
                    }
                })
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Meeting not found"));
    }

    @PutMapping("/meetings/{token}")
    @Operation(
            summary = "Update meeting information",
            description = "Edit the details of an existing meeting",
            tags = {"Meeting"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Meeting updated successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = MeetingResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid request parameters"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Meeting not found"
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @Transactional
    public ResponseEntity<MeetingResponse> updateMeeting(
            @PathVariable String token,
            @Valid @RequestBody MeetingRequest request) {
        log.info("Attempting to update meeting with token: {} and request: {}", token, request);
        cacheService.clearAllCaches(); // Consider if this is too broad - maybe evict specific caches?

        return meetingRepository.findByToken(token)
                .map(meeting -> {
                    log.debug("Found meeting to update: ID {}", meeting.getId());
                    // Store original scope for comparison if needed for complex logic, but processing should depend on final scope
                    // MeetingScope originalScope = meeting.getScope();

                    // Update basic fields unconditionally from request if they exist
                    meeting.setName(request.getName());
                    if (request.getCustomTypeName() != null) meeting.setCustomTypeName(request.getCustomTypeName());
                    if (request.getCustomCategory() != null) meeting.setCustomCategory(request.getCustomCategory());

                    // Update meeting type if provided
                    if (request.getMeetingType() != null) {
                        MeetingType meetingType = MeetingType.fromString(request.getMeetingType());
                        log.debug("Updating meeting type to: {}", meetingType);
                        meeting.setMeetingType(meetingType);
                    }

                    // Update points ONLY if type is CUSTOM and points are validly provided
                    // Use the potentially updated meetingType from above
                    if (meeting.getMeetingType() == MeetingType.CUSTOM) {
                        if (request.getPoints() != null) { // Check if points were provided in the request
                            if (request.getPoints() < 0) {
                                log.warn("Invalid points value {} provided for CUSTOM meeting", request.getPoints());
                                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Points must be positive");
                            }
                            log.debug("Updating points to: {}", request.getPoints());
                            meeting.setPoints(request.getPoints());
                            cacheService.clearMeetingCaches(token);
                            cacheService.clearCache("userProfile");
                        }
                        // If request.getPoints() is null for a CUSTOM meeting, decide if you want to keep old value or set a default/nullify
                        // Current logic keeps the old value if request.getPoints() is null.
                    } else {
                        // If type is not custom, points might be derived or fixed.
                        // Let's explicitly nullify points field if type is NOT custom to avoid confusion? Or set default based on type?
                        // For now, let's assume points are only relevant/settable for CUSTOM type. The getter in MeetingResponse should handle null.
                        // Alternatively, reset points based on the new non-CUSTOM type:
                        // switch (meeting.getMeetingType()) {
                        //    case GENERAL -> meeting.setPoints(2);
                        //    case SUBTEAM, TEAM_GENERAL -> meeting.setPoints(1);
                        // }
                    }


                    // --- REFACTORED SCOPE AND ASSOCIATION HANDLING ---

                    MeetingScope requestedScope = request.getScope(); // Scope from the incoming request
                    MeetingScope finalScope = meeting.getScope(); // Assume current scope initially

                    // 1. Update the scope on the meeting object if it's provided in the request
                    if (requestedScope != null) {
                        log.debug("Request scope is {}. Current meeting scope is {}.", requestedScope, meeting.getScope());
                        if (meeting.getScope() != requestedScope) {
                            log.info("Scope is changing from {} to {}", meeting.getScope(), requestedScope);
                            meeting.setScope(requestedScope);
                        }
                        finalScope = requestedScope; // Use the requested scope for processing
                    }
                    log.debug("Final scope for processing: {}", finalScope);


                    // 2. Process associations based on the *final* scope
                    if (finalScope == MeetingScope.SUBTEAM) {
                        log.debug("Processing for final scope: SUBTEAM");
                        // Must have a valid subteam name
                        String subteamName = request.getSubteam();
                        if (subteamName == null || subteamName.isBlank()) {
                            // Try to derive from ID if provided (only if exactly one ID is given)
                            if (request.getSubteamIds() != null && request.getSubteamIds().size() == 1) {
                                log.debug("Subteam name missing, but one ID provided. Looking up name for ID: {}", request.getSubteamIds().get(0));
                                Subteam subteam = subteamRepository.findById(request.getSubteamIds().get(0))
                                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subteam with ID " + request.getSubteamIds().get(0) + " not found for SUBTEAM scope"));
                                subteamName = subteam.getName();
                            } else {
                                log.error("Subteam name or exactly one Subteam ID required for SUBTEAM scope. Request: {}", request);
                                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Subteam name or exactly one Subteam ID required for SUBTEAM scope meetings");
                            }
                        }
                        log.debug("Setting single subteam name to: {}", subteamName);
                        meeting.setSubteam(subteamName);

                        log.debug("Clearing multi-subteam associations for meeting ID: {}", meeting.getId());
                        meetingSubteamRepository.deleteByMeetingId(meeting.getId());

                    } else if (finalScope == MeetingScope.MULTI_SUBTEAM) {
                        log.debug("Processing for final scope: MULTI_SUBTEAM");
                        // Must have valid subteam IDs
                        List<Long> requestedIds = request.getSubteamIds();
                        if (requestedIds == null || requestedIds.isEmpty()) {
                            log.error("Subteam IDs required for MULTI_SUBTEAM scope, but none provided. Request: {}", request);
                            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "At least one subteam ID required for MULTI_SUBTEAM scope meetings");
                        }

                        // Compare current associations with requested IDs to see if update is needed
                        java.util.Set<Long> currentSubteamIds = meetingSubteamRepository.findByMeetingId(meeting.getId())
                                .stream().map(ms -> ms.getSubteam().getId()).collect(Collectors.toSet());
                        java.util.Set<Long> requestedSubteamIds = new java.util.HashSet<>(requestedIds);
                        log.debug("Current associated subteam IDs: {}", currentSubteamIds);
                        log.debug("Requested subteam IDs: {}", requestedSubteamIds);


                        if (!currentSubteamIds.equals(requestedSubteamIds)) {
                            log.info("MULTI_SUBTEAM IDs changed. Updating associations for meeting ID: {}", meeting.getId());
                            // Clear existing associations
                            log.debug("Deleting existing associations...");
                            meetingSubteamRepository.deleteByMeetingId(meeting.getId());
                            // Create new associations
                            log.debug("Creating new associations...");
                            for (Long subteamId : requestedSubteamIds) {
                                Subteam subteam = subteamRepository.findById(subteamId)
                                        .orElseThrow(() -> {
                                            log.error("Subteam with ID {} not found during MULTI_SUBTEAM update", subteamId);
                                            return new ResponseStatusException(HttpStatus.NOT_FOUND, "Subteam with ID " + subteamId + " not found");
                                        });
                                MeetingSubteam meetingSubteam = new MeetingSubteam();
                                meetingSubteam.setMeeting(meeting);
                                meetingSubteam.setSubteam(subteam);
                                meetingSubteamRepository.save(meetingSubteam);
                                log.debug("Saved association with subteam ID: {}", subteamId);
                            }
                        } else {
                            log.debug("MULTI_SUBTEAM IDs have not changed. Skipping association update.");
                        }
                        // Ensure single subteam name is null for multi-subteam scope
                        log.debug("Setting single subteam name to null for MULTI_SUBTEAM scope.");
                        meeting.setSubteam(null);

                    } else { // finalScope == MeetingScope.GLOBAL
                        log.debug("Processing for final scope: GLOBAL");
                        // Clear multi-subteam associations
                        log.debug("Clearing multi-subteam associations for meeting ID: {}", meeting.getId());
                        meetingSubteamRepository.deleteByMeetingId(meeting.getId());
                        // Nullify single subteam name as well for GLOBAL
                        log.debug("Setting single subteam name to null for GLOBAL scope.");
                        meeting.setSubteam(null);
                    }

                    // --- END REFACTORED SCOPE HANDLING ---


                    // Save the updated meeting *after* all modifications
                    log.debug("Saving updated meeting entity: {}", meeting);
                    Meeting updatedMeeting = meetingRepository.save(meeting);
                    log.info("Meeting ID {} updated successfully.", updatedMeeting.getId());


                    // --- Create Response ---
                    log.debug("Fetching final subteam associations for response...");
                    List<MeetingResponse.SubteamInfo> subteamInfos = new ArrayList<>();
                    if (updatedMeeting.getScope() == MeetingScope.MULTI_SUBTEAM) {
                        // Fetch the *actually saved* associations for the response
                        subteamInfos = meetingSubteamRepository.findByMeetingId(updatedMeeting.getId())
                                .stream()
                                .map(ms -> {
                                    log.trace("Mapping subteam for response: ID={}, Name={}", ms.getSubteam().getId(), ms.getSubteam().getName());
                                    return new MeetingResponse.SubteamInfo(
                                            ms.getSubteam().getId(), ms.getSubteam().getName());
                                })
                                .collect(Collectors.toList());
                    }
                    log.debug("Final subteamInfos for response: {}", subteamInfos);


                    try {
                        // Generate QR Code (Consider doing this only if needed or cache effectively)
                        String qrData = "https://somtech.mx/api/attendance/scan/" + updatedMeeting.getToken();
                        log.debug("Generating QR code...");
                        String qrCodeImage = QrCodeGenerator.generateQRCodeImage(qrData, 250, 250); // Consider smaller size if appropriate

                        MeetingResponse response = new MeetingResponse(
                                updatedMeeting.getId(),
                                updatedMeeting.getToken(),
                                qrCodeImage, // Sending base64 image in response might be large
                                updatedMeeting.getName(),
                                updatedMeeting.getMeetingType().toString(),
                                updatedMeeting.getCustomTypeName(),
                                updatedMeeting.getCustomCategory(),
                                updatedMeeting.getPoints(),
                                updatedMeeting.getScope(), // Use the final scope from updatedMeeting
                                subteamInfos.isEmpty() ? null : subteamInfos // Send null if list is empty
                        );
                        log.debug("Successfully created MeetingResponse object.");

                        return ResponseEntity.ok(response);
                    } catch (Exception e) {
                        log.error("Error generating QR code for meeting " + updatedMeeting.getToken(), e);
                        // Even if QR fails, maybe return the rest of the data with a warning or null QR?
                        // For now, throwing internal server error.
                        throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong while preparing the response (QR generation failed)");
                    }
                })
                .orElseThrow(() -> {
                    log.warn("Meeting not found with token: {}", token);
                    return new ResponseStatusException(HttpStatus.NOT_FOUND, "Meeting not found");
                });
    }

    @DeleteMapping("/meetings/{token}")
    @SecurityRequirement(name = "Bearer Authentication")
    @Operation(
            summary = "Delete meeting",
            description = "Remove a meeting and all its associations",
            tags = {"Meeting"}
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Meeting deleted successfully"),
            @ApiResponse(responseCode = "404", description = "Meeting not found")
    })
    @Transactional
    public ResponseEntity<Void> deleteMeeting(@PathVariable String token) {
        return meetingRepository.findByToken(token)
                .map(meeting -> {
                    // First delete any subteam associations if this is a MULTI_SUBTEAM meeting
                    if (meeting.getScope() == MeetingScope.MULTI_SUBTEAM) {
                        meetingSubteamRepository.deleteByMeetingId(meeting.getId());
                    }

                    meetingRepository.delete(meeting);
                    attendanceRepository.deleteByMeetingId(meeting.getId());
                    absenceRequestRepository.deleteByMeetingId(meeting.getId());

                    // Clear meeting QR code cache
                    cacheService.evictCacheEntry("meetingQrCode", token);
                    cacheService.clearCache("userProfile");

                    return ResponseEntity.ok().<Void>build();
                })
                .orElse(ResponseEntity.notFound().build());
    }
}