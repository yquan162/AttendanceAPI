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
import org.somtech.model.*;
import org.somtech.repository.AttendanceRepository;
import org.somtech.repository.MeetingRepository;
import org.somtech.repository.UserRepository;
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

    @Autowired
    private MeetingRepository meetingRepository;

    @Autowired
    private AttendanceRepository attendanceRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    @Qualifier("scanRateLimiter")
    private RateLimiter scanRateLimiter;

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
                    description = "Invalid/expired token",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Bad Request\", \"message\": \"Invalid token\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthenticated access",
                    content = @Content(mediaType = "application/json")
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
    @PostMapping("/scan")
    public ResponseEntity<AttendanceResponse> scanQrCode(
            @RequestBody AttendanceScanRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {

        scanRateLimiter.acquire();
        boolean result = scanRateLimiter.tryAcquire(1, 50, TimeUnit.MILLISECONDS);
        if (!result) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
        }

        Meeting meeting = meetingRepository.findByToken(request.getToken())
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

        try {
            attendanceRepository.save(attendance);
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
