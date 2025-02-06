package org.somtech.controller;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.somtech.dto.*;
import org.somtech.model.Attendance;
import org.somtech.model.Meeting;
import org.somtech.model.MeetingType;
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
@Tag(name = "Meeting", description = "Meeting endpoints")
@RequestMapping("/api/admin")
public class MeetingController {

    @Autowired
    private MeetingRepository meetingRepository;

    @Autowired
    private AttendanceRepository attendanceRepository;

    @SecurityRequirement(name = "Bearer Authentication")
    @PostMapping("/meetings")
    public ResponseEntity<MeetingResponse> createMeeting(@RequestBody MeetingRequest request) {
        String token = UUID.randomUUID().toString();
        Meeting meeting = new Meeting();
        meeting.setMeetingType(MeetingType.valueOf(request.getMeetingType().toUpperCase()));
        meeting.setSubteam(request.getSubteam());
        meeting.setToken(token);
        meeting.setActive(true);
        meeting.setCreatedAt(LocalDateTime.now());
        meetingRepository.save(meeting);

        String qrData = "https://somtech.mx/api/attendance/scan?token=" + token;
        try {
            String qrCodeImage = QrCodeGenerator.generateQRCodeImage(qrData, 250, 250);
            MeetingResponse response = new MeetingResponse(meeting.getId(), token, qrCodeImage);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    // Existing getAllMeetings and getMeetingByToken methods...

    @SecurityRequirement(name = "Bearer Authentication")
    @GetMapping("/meetings")
    public List<MeetingDto> getAllMeetings() {
        return meetingRepository.findAll().stream()
                .map(MeetingDto::new)
                .collect(Collectors.toList());
    }

    @SecurityRequirement(name = "Bearer Authentication")
    @GetMapping("/meetings/{token}")
    public ResponseEntity<MeetingDetailsDto> getMeetingByToken(@PathVariable String token) {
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

    // New status update method
    @SecurityRequirement(name = "Bearer Authentication")
    @PutMapping("/meetings/{token}/status")
    public ResponseEntity<MeetingDto> updateMeetingStatus(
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