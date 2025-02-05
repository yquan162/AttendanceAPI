package org.somtech.controller;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.somtech.dto.UserProfileDto;
import org.somtech.dto.AttendanceHistoryDto;
import org.somtech.model.Attendance;
import org.somtech.model.Meeting;
import org.somtech.model.MeetingType;
import org.somtech.model.User;
import org.somtech.repository.AttendanceRepository;
import org.somtech.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@Tag(name = "User", description = "User endpoints")
@RequestMapping("/api/users")
public class UserController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AttendanceRepository attendanceRepository;

    @SecurityRequirement(name = "Bearer Authentication")
    @GetMapping("/me")
    public UserProfileDto getCurrentUser(@AuthenticationPrincipal UserDetails userDetails) {
        User user = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found"));

        List<Attendance> attendances = attendanceRepository.findByUserIdWithMeeting(user.getId());

        List<AttendanceHistoryDto> attendanceHistory = attendances.stream()
                .map(attendance -> {
                    Meeting meeting = attendance.getMeeting();
                    int points = calculatePoints(meeting.getMeetingType());
                    return new AttendanceHistoryDto(
                            attendance.getTimestamp(),
                            meeting.getMeetingType().toString(),
                            points
                    );
                })
                .collect(Collectors.toList());

        int totalPoints = attendanceHistory.stream()
                .mapToInt(AttendanceHistoryDto::getPoints)
                .sum();

        return new UserProfileDto(
                user.getId(),
                user.getUsername(),
                user.getRole(),
                attendanceHistory,
                totalPoints
        );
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