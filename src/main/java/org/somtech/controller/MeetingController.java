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
import org.somtech.model.entity.Attendance;
import org.somtech.model.entity.Meeting;
import org.somtech.model.enumerated.MeetingType;
import org.somtech.model.request.MeetingRequest;
import org.somtech.model.request.MeetingStatusRequest;
import org.somtech.model.response.MeetingResponse;
import org.somtech.model.response.PaginatedResponse;
import org.somtech.repository.AttendanceRepository;
import org.somtech.repository.MeetingRepository;
import org.somtech.util.QrCodeGenerator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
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
public class MeetingController {

    @Autowired
    private MeetingRepository meetingRepository;

    @Autowired
    private AttendanceRepository attendanceRepository;

    @PostMapping("/meetings")
    @Operation(
            summary = "Create new meeting",
            description = "Create meeting with either predefined type or custom type",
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
                    "customCategory": "Special Events"
                }"""
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid custom type parameters",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = """
                {
                    "timestamp": "2024-02-25T14:35:22Z",
                    "status": 400,
                    "error": "Bad Request",
                    "message": "Custom type name must be between 3-50 characters",
                    "path": "/api/admin/meetings"
                }"""
                            )
                    )
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @CacheEvict(value = {"meetingList", "meetingDetails"}, allEntries = true)
    public ResponseEntity<MeetingResponse> createMeeting(@Valid @RequestBody MeetingRequest request) {
        Meeting meeting = new Meeting();
        meeting.setName(request.getName());

        MeetingType meetingType = MeetingType.fromString(request.getMeetingType());
        meeting.setMeetingType(meetingType);

        // Handle meeting type-specific logic
        switch (meetingType) {
            case GENERAL:
                meeting.setPoints(2);
                break;

            case SUBTEAM:
                if (request.getSubteam() == null || request.getSubteam().isBlank()) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Subteam required for SUBTEAM meetings");
                }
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
                }
                break;
        }

        // Set subteam (nullable for CUSTOM and TEAM_GENERAL)
        meeting.setSubteam(request.getSubteam());

        // Generate token and QR code (existing code)
        String token = UUID.randomUUID().toString();
        meeting.setToken(token);
        meeting.setActive(true);
        meeting.setCreatedAt(LocalDateTime.now());
        meetingRepository.save(meeting);

        try {
            String qrData = "https://somtech.mx/api/attendance/scan/" + meeting.getToken();
            String qrCodeImage = QrCodeGenerator.generateQRCodeImage(qrData, 250, 250);
            MeetingResponse response = new MeetingResponse(
                    meeting.getId(),
                    token,
                    qrCodeImage,
                    meeting.getName(),
                    meetingType.toString(),
                    meeting.getCustomTypeName(),
                    meeting.getCustomCategory(),
                    meeting.getPoints()  // Add points to response
            );
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    // Existing getAllMeetings and getMeetingByToken methods...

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
                            array = @ArraySchema(schema = @Schema(implementation = MeetingDto.class)),
                            examples = @ExampleObject(
                                    value = "[{\"id\":1,\"name\":\"General Assembly\",\"active\":true}]"
                            )
                    )
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @Cacheable(value = "meetingList", key = "{#page, #size, #sort}")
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

    @Operation(
            summary = "Get meeting details",
            description = "Retrieve attendance records and metadata for a specific meeting",
            tags = {"Meeting"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Meeting details retrieved successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = PaginatedResponse.class),
                            examples = @ExampleObject(
                                    value = """
                {
                    "content": [
                        {
                            "userId": 456,
                            "username": "jane.smith",
                            "timestamp": "2024-02-25T14:30:00",
                            "status": "PRESENT"
                        }
                    ],
                    "metadata": {
                        "meetingId": 789,
                        "meetingName": "Spring Security Workshop",
                        "qrCodeImage": "iVBORw0KGgoAAAANSUhEUgAAA..."
                    },
                    "currentPage": 0,
                    "pageSize": 10,
                    "totalItems": 35,
                    "totalPages": 4,
                    "sort": {
                        "orders": ["timestamp,desc"]
                    }
                }"""
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Meeting not found",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = """
                {
                    "timestamp": "2024-02-25T14:35:22Z",
                    "status": 404,
                    "error": "Not Found",
                    "message": "Meeting not found",
                    "path": "/api/admin/meetings/abc123"
                }"""
                            )
                    )
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @GetMapping("/meetings/{token}")
    @Cacheable(value = "meetingDetails", key = "{#token, #page, #size}")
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

                    // Get paginated attendance
                    Pageable pageable = PageRequest.of(page, size);
                    Page<Attendance> attendancesPage = attendanceRepository.findByMeetingId(meeting.getId(), pageable);

                    List<AttendanceDto> content = attendancesPage.getContent().stream()
                            .map(a -> new AttendanceDto(
                                    a.getUser().getId(),
                                    a.getUser().getUsername(),
                                    a.getTimestamp(),
                                    a.getStatus().name()))
                            .collect(Collectors.toList());

                    return ResponseEntity.ok(
                            new PaginatedResponse<>(attendancesPage, content, metadata)
                    );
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
            return ""; // Handle error appropriately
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
    @Caching(evict = {
            @CacheEvict(value = "meetingList", allEntries = true),
            @CacheEvict(value = "meetingDetails", key = "#token")
    })
    public ResponseEntity<MeetingDto> updateMeetingStatus(
            @Parameter(description = "Meeting token", example = "550e8400-e29b-41d4-a716-446655440000")
            @PathVariable String token,
            @RequestBody MeetingStatusRequest statusRequest
    ) {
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
    @Cacheable(value = "meetingQrCode", key = "#token")
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<byte[]> getMeetingQRCode(@PathVariable String token) {
        return meetingRepository.findByToken(token)
                .map(meeting -> {
                    try {
                        String qrData = "https://somtech.mx/api/attendance/scan/" + meeting.getToken();
                        byte[] qrCodeBytes = QrCodeGenerator.generateQRCodeImageBytes(qrData, 256, 256);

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
}