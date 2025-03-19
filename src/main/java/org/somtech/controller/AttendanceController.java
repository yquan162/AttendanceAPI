package org.somtech.controller;

import com.google.common.util.concurrent.RateLimiter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.somtech.model.entity.Attendance;
import org.somtech.model.entity.Meeting;
import org.somtech.model.entity.User;
import org.somtech.model.enumerated.AttendanceStatus;
import org.somtech.model.response.AttendanceResponse;
import org.somtech.repository.AttendanceRepository;
import org.somtech.repository.MeetingRepository;
import org.somtech.repository.UserRepository;
import org.somtech.security.CacheService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

@RestController
@Tag(name = "Attendance", description = "Attendance endpoints")
@RequestMapping("/api/attendance")
public class AttendanceController {

    private final MeetingRepository meetingRepository;
    private final AttendanceRepository attendanceRepository;
    private final UserRepository userRepository;
    private final CacheService cacheService;
    private final RateLimiter scanRateLimiter;

    @Autowired
    public AttendanceController(
            MeetingRepository meetingRepository,
            AttendanceRepository attendanceRepository,
            UserRepository userRepository,
            CacheService cacheService,
            @Qualifier("scanRateLimiter") RateLimiter scanRateLimiter) {
        this.meetingRepository = meetingRepository;
        this.attendanceRepository = attendanceRepository;
        this.userRepository = userRepository;
        this.cacheService = cacheService;
        this.scanRateLimiter = scanRateLimiter;
    }

    @PostMapping("/scan/{token}")
    @Operation(
            summary = "Record attendance",
            description = "Scan QR code to register meeting attendance",
            tags = {"Attendance"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Attendance recorded",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = AttendanceResponse.class),
                            examples = @ExampleObject(
                                    value = "{\"message\": \"Attendance recorded successfully\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid/expired token or meeting inactive",
                    content = @Content(
                            mediaType = "application/json",
                            examples = {
                                    @ExampleObject(name = "invalid_token", value = "{\"error\": \"Bad Request\", \"message\": \"Invalid token\"}"),
                                    @ExampleObject(name = "inactive_meeting", value = "{\"error\": \"Bad Request\", \"message\": \"Meeting is not active\"}")
                            }
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Authentication failure",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = """
                    {
                        "timestamp": "2024-02-23T14:30:45Z",
                        "status": 401,
                        "error": "Unauthorized",
                        "message": "Full authentication required",
                        "path": "/api/attendance/scan/abc123"
                    }"""
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "429",
                    description = "Too many requests",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Too Many Requests\", \"message\": null}"
                            )
                    )
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<AttendanceResponse> scanQrCode(
            @PathVariable String token,
            @AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Full authentication required");
        }

        scanRateLimiter.acquire();
        boolean result = scanRateLimiter.tryAcquire(1, 50, TimeUnit.MILLISECONDS);
        if (!result) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
        }

        Meeting meeting = meetingRepository.findByToken(token)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid token"));

        if (!meeting.isActive()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Meeting is not active");
        }

        User user = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        Optional<Attendance> existingAttendance = attendanceRepository.findByUserIdAndMeetingId(user.getId(), meeting.getId());
        if (existingAttendance.isPresent()) {
            String message = existingAttendance.get().getStatus() == AttendanceStatus.EXCUSED
                    ? "You have an excused absence for this meeting"
                    : "You have already recorded attendance for this meeting";
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }

        Attendance attendance = new Attendance();
        attendance.setUser(user);
        attendance.setMeeting(meeting);
        attendance.setTimestamp(LocalDateTime.now());
        attendance.setStatus(AttendanceStatus.PRESENT);

        try {
            attendanceRepository.save(attendance);

            // Clear relevant caches - UPDATED
            cacheService.evictCacheEntry("meetingDetails", token);  // Use token here
            cacheService.evictCacheEntry("userProfile", user.getId().toString());

            return ResponseEntity.ok(new AttendanceResponse("Attendance recorded successfully"));
        } catch (DataIntegrityViolationException e) {
            // Handle the rare case of a race condition
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "You have already recorded attendance for this meeting"
            );
        }
    }
}