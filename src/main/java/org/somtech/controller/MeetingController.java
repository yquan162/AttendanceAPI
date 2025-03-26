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
import org.somtech.repository.AttendanceRepository;
import org.somtech.repository.MeetingRepository;
import org.somtech.repository.MeetingSubteamRepository;
import org.somtech.repository.SubteamRepository;
import org.somtech.security.RequiresAccessLevel;
import org.somtech.security.service.CacheService;
import org.somtech.util.QrCodeGenerator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
@RequestMapping("/api/admin")
@RequiresAccessLevel({0, 1, 2})
public class MeetingController {
    private static final Logger log = LoggerFactory.getLogger(MeetingController.class);

    private final MeetingRepository meetingRepository;
    private final AttendanceRepository attendanceRepository;
    private final SubteamRepository subteamRepository;
    private final MeetingSubteamRepository meetingSubteamRepository;
    private final CacheService cacheService;

    @Autowired
    public MeetingController(
            MeetingRepository meetingRepository,
            AttendanceRepository attendanceRepository,
            SubteamRepository subteamRepository,
            MeetingSubteamRepository meetingSubteamRepository,
            CacheService cacheService) {
        this.meetingRepository = meetingRepository;
        this.attendanceRepository = attendanceRepository;
        this.subteamRepository = subteamRepository;
        this.meetingSubteamRepository = meetingSubteamRepository;
        this.cacheService = cacheService;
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
                                            "scope": "SUBTEAM"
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
                    subteamInfos.isEmpty() ? null : subteamInfos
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
            description = "Retrieve attendance records and metadata for a specific meeting"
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

                    // Get paginated attendance
                    Pageable pageable = PageRequest.of(page, size);
                    Page<Attendance> attendancesPage = attendanceRepository.findByMeetingId(meeting.getId(), pageable);

                    List<AttendanceDto> content = attendancesPage.getContent().stream()
                            .map(a -> new AttendanceDto(
                                    a.getUser().getId(),
                                    a.getUser().getUsername(),
                                    a.getUser().getRealName(),
                                    a.getTimestamp(),
                                    a.getStatus().name()))
                            .collect(Collectors.toList());

                    PaginatedResponse<AttendanceDto> response = new PaginatedResponse<>(
                            attendancesPage, content, metadata
                    );

                    return ResponseEntity.ok(response);
                })
                .orElse(ResponseEntity.notFound().build());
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
    public ResponseEntity<MeetingResponse> updateMeeting(
            @PathVariable String token,
            @Valid @RequestBody MeetingRequest request) {

        return meetingRepository.findByToken(token)
                .map(meeting -> {
                    // Update basic meeting information
                    meeting.setName(request.getName());

                    // Update meeting type if provided
                    if (request.getMeetingType() != null) {
                        MeetingType meetingType = MeetingType.fromString(request.getMeetingType());
                        meeting.setMeetingType(meetingType);
                    }

                    // Update scope if provided
                    if (request.getScope() != null) {
                        // If changing scope, handle potential data requirements
                        if (meeting.getScope() != request.getScope()) {
                            meeting.setScope(request.getScope());

                            // Handle specific scope requirements
                            if (request.getScope() == MeetingScope.SUBTEAM) {
                                // SUBTEAM scope requires a subteam name
                                if (request.getSubteam() != null && !request.getSubteam().isBlank()) {
                                    meeting.setSubteam(request.getSubteam());
                                } else if (request.getSubteamIds() != null && request.getSubteamIds().size() == 1) {
                                    // Look up subteam name from ID
                                    Subteam subteam = subteamRepository.findById(request.getSubteamIds().get(0))
                                            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                                                    "Subteam with ID " + request.getSubteamIds().get(0) + " not found"));
                                    meeting.setSubteam(subteam.getName());
                                } else if (meeting.getSubteam() == null || meeting.getSubteam().isBlank()) {
                                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                                            "Subteam name required for SUBTEAM scope meetings");
                                }

                                // Clear any multi-subteam associations when changing to SUBTEAM scope
                                meetingSubteamRepository.deleteByMeetingId(meeting.getId());
                            } else if (request.getScope() == MeetingScope.MULTI_SUBTEAM) {
                                // MULTI_SUBTEAM scope requires subteam IDs
                                if (request.getSubteamIds() == null || request.getSubteamIds().isEmpty()) {
                                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                                            "At least one subteam ID required for MULTI_SUBTEAM scope meetings");
                                }

                                // Clear existing associations before creating new ones
                                meetingSubteamRepository.deleteByMeetingId(meeting.getId());

                                // Create new associations
                                for (Long subteamId : request.getSubteamIds()) {
                                    Subteam subteam = subteamRepository.findById(subteamId)
                                            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                                                    "Subteam with ID " + subteamId + " not found"));

                                    MeetingSubteam meetingSubteam = new MeetingSubteam();
                                    meetingSubteam.setMeeting(meeting);
                                    meetingSubteam.setSubteam(subteam);
                                    meetingSubteamRepository.save(meetingSubteam);
                                }
                            } else if (request.getScope() == MeetingScope.GLOBAL) {
                                // For GLOBAL scope, clear subteam associations but keep the subteam field
                                // for historical/informational purposes
                                meetingSubteamRepository.deleteByMeetingId(meeting.getId());
                            }
                        }
                    }

                    // Update points if provided and it's a CUSTOM meeting type
                    if (meeting.getMeetingType() == MeetingType.CUSTOM && request.getPoints() != null) {
                        if (request.getPoints() < 0) {
                            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Points must be positive");
                        }
                        meeting.setPoints(request.getPoints());
                    }

                    // Update custom type fields if provided
                    if (request.getCustomTypeName() != null) {
                        meeting.setCustomTypeName(request.getCustomTypeName());
                    }

                    if (request.getCustomCategory() != null) {
                        meeting.setCustomCategory(request.getCustomCategory());
                    }

                    // Save the updated meeting
                    Meeting updatedMeeting = meetingRepository.save(meeting);

                    // Get subteam info for multi-subteam meetings
                    List<MeetingResponse.SubteamInfo> subteamInfos = new ArrayList<>();
                    if (updatedMeeting.getScope() == MeetingScope.MULTI_SUBTEAM) {
                        subteamInfos = meetingSubteamRepository.findByMeetingId(updatedMeeting.getId())
                                .stream()
                                .map(ms -> new MeetingResponse.SubteamInfo(
                                        ms.getSubteam().getId(), ms.getSubteam().getName()))
                                .collect(Collectors.toList());
                    }

                    try {
                        String qrData = "https://somtech.mx/api/attendance/scan/" + updatedMeeting.getToken();
                        String qrCodeImage = QrCodeGenerator.generateQRCodeImage(qrData, 250, 250);

                        MeetingResponse response = new MeetingResponse(
                                updatedMeeting.getId(),
                                updatedMeeting.getToken(),
                                qrCodeImage,
                                updatedMeeting.getName(),
                                updatedMeeting.getMeetingType().toString(),
                                updatedMeeting.getCustomTypeName(),
                                updatedMeeting.getCustomCategory(),
                                updatedMeeting.getPoints(),
                                updatedMeeting.getScope(),
                                subteamInfos.isEmpty() ? null : subteamInfos
                        );

                        return ResponseEntity.ok(response);
                    } catch (Exception e) {
                        throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                                "Something went wrong while making the QR code");
                    }
                })
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Meeting not found"));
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
    public ResponseEntity<Void> deleteMeeting(@PathVariable String token) {
        return meetingRepository.findByToken(token)
                .map(meeting -> {
                    // First delete any subteam associations if this is a MULTI_SUBTEAM meeting
                    if (meeting.getScope() == MeetingScope.MULTI_SUBTEAM) {
                        meetingSubteamRepository.deleteByMeetingId(meeting.getId());
                    }

                    meetingRepository.delete(meeting);

                    // Clear meeting QR code cache
                    cacheService.evictCacheEntry("meetingQrCode", token);

                    return ResponseEntity.ok().<Void>build();
                })
                .orElse(ResponseEntity.notFound().build());
    }
}