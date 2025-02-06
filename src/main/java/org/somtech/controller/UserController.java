package org.somtech.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.somtech.dto.AbsenceRequestDto;
import org.somtech.dto.AbsenceRequestSubmissionDto;
import org.somtech.dto.UserProfileDto;
import org.somtech.dto.AttendanceHistoryDto;
import org.somtech.dto.MeetingDto;
import org.somtech.dto.UnattendedMeetingDto;
import org.somtech.model.*;
import org.somtech.repository.AbsenceRequestRepository;
import org.somtech.repository.AttendanceRepository;
import org.somtech.repository.MeetingRepository;
import org.somtech.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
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
    private AttendanceRepository attendanceRepository;

    @Autowired
    private AbsenceRequestRepository absenceRequestRepository;

    @Autowired
    private MeetingRepository meetingRepository;

    @Operation(summary = "Submit absence request")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Absence request submitted"),
            @ApiResponse(responseCode = "400", description = "Invalid request data"),
            @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @PostMapping("/me/absences")
    public AbsenceRequestDto submitAbsenceRequest(
            @RequestBody AbsenceRequestSubmissionDto submission,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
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
    @Operation(
            summary = "Get current user profile",
            description = "Returns authenticated user's details with attendance history and points"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User profile retrieved"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "404", description = "User not found")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @GetMapping("/me")
    public UserProfileDto getCurrentUser(@AuthenticationPrincipal UserDetails userDetails) {
        User user = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found"));

        List<Attendance> attendances = attendanceRepository.findByUserIdWithMeeting(user.getId());

        List<AttendanceHistoryDto> attendanceHistory = attendances.stream()
                .map(attendance -> {
                    Meeting meeting = attendance.getMeeting();
                    return new AttendanceHistoryDto(
                            attendance.getTimestamp(),
                            meeting.getMeetingType().toString(),
                            meeting.getName(),  // <-- Added meeting name
                            calculatePoints(meeting.getMeetingType()),
                            attendance.getStatus().name()
                    );
                })
                .collect(Collectors.toList());

        int totalPoints = attendanceHistory.stream()
                .mapToInt(AttendanceHistoryDto::getPoints)
                .sum();

        List<AbsenceRequest> absenceRequests = absenceRequestRepository.findByUser(user);
        List<AbsenceRequestDto> absenceRequestDtos = absenceRequests.stream()
                .map(AbsenceRequestDto::new)
                .collect(Collectors.toList());
        return new UserProfileDto(
                user.getId(),
                user.getUsername(),
                user.getRole(),
                attendanceHistory,
                totalPoints,
                absenceRequestDtos
        );
    }

    @Operation(summary = "Get unattended meetings", description = "Retrieve meetings the user hasn't attended")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "List of unattended meetings"),
            @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @GetMapping("/me/unattended-meetings")
    public List<UnattendedMeetingDto> getUnattendedMeetings(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        User user = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        return meetingRepository.findMeetingsNotAttendedByUser(user).stream()
                .map(UnattendedMeetingDto::new)
                .collect(Collectors.toList());
    }

    private int calculatePoints(MeetingType type) {
        switch (type) {
            case GENERAL: return 2;
            case SUBTEAM:
            case TEAM_GENERAL: return 1;
            default: return 0;
        }
    }
}