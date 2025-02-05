package org.somtech.controller;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.somtech.dto.MeetingRequest;
import org.somtech.dto.MeetingResponse;
import org.somtech.model.Meeting;
import org.somtech.model.MeetingType;
import org.somtech.repository.MeetingRepository;
import org.somtech.util.QrCodeGenerator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.UUID;

@RestController
@Tag(name = "Meeting", description = "Meeting endpoints")
@RequestMapping("/api/admin")
public class MeetingController {

    @Autowired
    private MeetingRepository meetingRepository;

    @SecurityRequirement(name = "Bearer Authentication")
    @PostMapping("/meetings")
    public ResponseEntity<MeetingResponse> createMeeting(@RequestBody MeetingRequest request) {
        // Create a unique token for this meeting (for instance, using UUID)
        String token = UUID.randomUUID().toString();

        Meeting meeting = new Meeting();
        meeting.setMeetingType(MeetingType.valueOf(request.getMeetingType().toUpperCase()));
        // For subteam meetings, set the subteam value (can be null otherwise)
        meeting.setSubteam(request.getSubteam());
        meeting.setToken(token);
        meeting.setActive(true);
        meeting.setCreatedAt(LocalDateTime.now());

        meetingRepository.save(meeting);

        // Construct the data to be embedded in the QR code.
        // For example, you might include the token in a URL that your client app recognizes.
        String qrData = "https://somtech.mx/api/attendance/scan?token=" + token;
        String qrCodeImage;
        try {
            qrCodeImage = QrCodeGenerator.generateQRCodeImage(qrData, 250, 250);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }

        MeetingResponse response = new MeetingResponse(meeting.getId(), token, qrCodeImage);
        return ResponseEntity.ok(response);
    }

    // You could also add endpoints to disable a meeting (set active to false)
    // or to retrieve attendance records for a meeting.
}
