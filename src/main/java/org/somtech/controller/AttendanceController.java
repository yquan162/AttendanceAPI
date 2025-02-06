package org.somtech.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.somtech.dto.AttendanceResponse;
import org.somtech.dto.AttendanceScanRequest;
import org.somtech.model.Attendance;
import org.somtech.model.Meeting;
import org.somtech.model.User;
import org.somtech.repository.AttendanceRepository;
import org.somtech.repository.MeetingRepository;
import org.somtech.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;


import java.time.LocalDateTime;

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

    @Operation(
            summary = "Record attendance",
            description = "Scan QR code to record user attendance for a meeting"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Attendance recorded"),
            @ApiResponse(responseCode = "400", description = "Invalid/expired token or already attended"),
            @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @PostMapping("/scan")
    public ResponseEntity<AttendanceResponse> scanQrCode(
            @RequestBody AttendanceScanRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {

        Meeting meeting = meetingRepository.findByToken(request.getToken())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid token"));

        if (!meeting.isActive()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Meeting is not active");
        }

        User user = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        // Check if user has already attended this meeting
        if (attendanceRepository.findByUserIdAndMeetingId(user.getId(), meeting.getId()).isPresent()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "You have already recorded attendance for this meeting"
            );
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
