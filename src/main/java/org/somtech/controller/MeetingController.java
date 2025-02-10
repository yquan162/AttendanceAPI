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
import org.somtech.dto.*;
import org.somtech.model.*;
import org.somtech.model.request.MeetingRequest;
import org.somtech.model.request.MeetingStatusRequest;
import org.somtech.model.response.MeetingResponse;
import org.somtech.repository.AttendanceRepository;
import org.somtech.repository.MeetingRepository;
import org.somtech.util.QrCodeGenerator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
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
            description = "Generate meeting with unique QR code token",
            tags = {"Admin"}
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
                    "name": "Team Workshop"
                }"""
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid meeting type",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Bad Request\", \"message\": \"Invalid meeting type\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized access",
                    content = @Content(mediaType = "application/json")
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<MeetingResponse> createMeeting(@RequestBody MeetingRequest request) {
        String token = UUID.randomUUID().toString();
        Meeting meeting = new Meeting();
        meeting.setName(request.getName());
        meeting.setMeetingType(MeetingType.valueOf(request.getMeetingType().toUpperCase()));
        meeting.setSubteam(request.getSubteam());
        meeting.setToken(token);
        meeting.setActive(true);
        meeting.setCreatedAt(LocalDateTime.now());
        meetingRepository.save(meeting);

        String qrData = "https://somtech.mx/api/attendance/scan/" + meeting.getToken(); // Just the token, not a URL
        try {
            String qrCodeImage = QrCodeGenerator.generateQRCodeImage(qrData, 250, 250);
            MeetingResponse response = new MeetingResponse(
                    meeting.getId(), token, qrCodeImage, meeting.getName());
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
            tags = {"Admin"}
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
    public List<MeetingDto> getAllMeetings() {
        return meetingRepository.findAll().stream()
                .map(MeetingDto::new)
                .collect(Collectors.toList());
    }

    @GetMapping("/meetings/{token}")
    @Operation(
            summary = "Get meeting details",
            description = "Retrieve attendance records for a meeting",
            tags = {"Admin"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Meeting details",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = MeetingDetailsDto.class),
                            examples = @ExampleObject(
                                    value = """
                {
                    "id": 5,
                    "name": "Safety Training",
                    "attendances": [
                        {"userId":1,"username":"john","timestamp":"2023-07-25T09:05:00"}
                    ],
                    "totalPoints": 15
                }"""
                            )
                    )
            ),
            @ApiResponse(responseCode = "404", description = "Meeting not found")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<MeetingDetailsDto> getMeetingByToken(@Parameter(description = "Meeting token", example = "550e8400-e29b-41d4-a716-446655440000") @PathVariable String token) {
        return meetingRepository.findByToken(token)
                .map(meeting -> {
                    List<Attendance> attendances = attendanceRepository.findByMeetingIdWithUser(meeting.getId());
                    int totalPoints = attendances.size() * getPointsPerMeeting(meeting.getMeetingType());
                    List<AttendanceDto> attendanceDtos = attendances.stream()
                            .map(a -> new AttendanceDto(
                                    a.getUser().getId(),
                                    a.getUser().getUsername(),
                                    a.getTimestamp()
                            ))
                            .collect(Collectors.toList());
                    return ResponseEntity.ok(
                            new MeetingDetailsDto(meeting, attendanceDtos, totalPoints)
                    );
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/meetings/{token}/status")
    @Operation(
            summary = "Toggle meeting activity",
            description = "Activate/deactivate a meeting",
            tags = {"Admin"}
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

    private int getPointsPerMeeting(MeetingType type) {
        return type == MeetingType.GENERAL ? 2 : 1;
    }
}