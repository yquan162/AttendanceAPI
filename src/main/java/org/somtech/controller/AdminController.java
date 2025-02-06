package org.somtech.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.somtech.dto.AbsenceRequestDto;
import org.somtech.dto.AbsenceRequestResponseDto;
import org.somtech.model.*;
import org.somtech.dto.UserDto;
import org.somtech.repository.AbsenceRequestRepository;
import org.somtech.repository.AttendanceRepository;
import org.somtech.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin")
@Tag(
        name = "Admin",
        description = "User management operations (Admin only)"
)
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AbsenceRequestRepository absenceRequestRepository;

    @Autowired
    private AttendanceRepository attendanceRepository;

    @Autowired
    private final PasswordEncoder passwordEncoder;

    @Autowired
    public AdminController(
            UserRepository userRepository,
            AbsenceRequestRepository absenceRequestRepository,
            AttendanceRepository attendanceRepository,
            PasswordEncoder passwordEncoder  // Add this parameter
    ) {
        this.userRepository = userRepository;
        this.absenceRequestRepository = absenceRequestRepository;
        this.attendanceRepository = attendanceRepository;
        this.passwordEncoder = passwordEncoder;  // Initialize here
    }

    @Operation(
            summary = "List all users",
            description = "Retrieve paginated list of all system users"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Users retrieved"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Insufficient privileges")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @GetMapping("/users")
    public List<UserDto> getAllUsers() {
        return userRepository.findAll().stream()
                .map(user -> new UserDto(user.getId(), user.getUsername(), user.getRole()))
                .collect(Collectors.toList());
    }

    @Operation(
            summary = "Get user by ID",
            description = "Retrieve detailed information about a specific user"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User found"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Insufficient privileges"),
            @ApiResponse(responseCode = "404", description = "User not found")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @GetMapping("/users/{id}")
    public ResponseEntity<UserDto> getUser(@PathVariable Long id) {
        return userRepository.findById(id)
                .map(user -> new UserDto(user.getId(), user.getUsername(), user.getRole()))
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @Operation(
            summary = "Delete user",
            description = "Permanently remove a user from the system"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User deleted"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Insufficient privileges"),
            @ApiResponse(responseCode = "404", description = "User not found")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @DeleteMapping("/users/{id}")
    public ResponseEntity<?> deleteUser(@PathVariable Long id) {
        if (userRepository.existsById(id)) {
            userRepository.deleteById(id);
            return ResponseEntity.ok().build();
        }
        return ResponseEntity.notFound().build();
    }

    @Operation(
            summary = "Update user role",
            description = "Change a user's role. Valid roles: ROLE_USER, ROLE_ADMIN"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Role updated"),
            @ApiResponse(responseCode = "400", description = "Invalid role specified"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Insufficient privileges"),
            @ApiResponse(responseCode = "404", description = "User not found")
    })
    // Updated endpoint: now accepts a RoleUpdateRequest instead of a raw String.
    @SecurityRequirement(name = "Bearer Authentication")
    @PutMapping("/users/{id}/role")
    public ResponseEntity<UserDto> updateUserRole(@PathVariable Long id, @RequestBody RoleUpdateRequest roleUpdateRequest) {
        String newRole = roleUpdateRequest.getNewRole();
        return userRepository.findById(id)
                .map(user -> {
                    // Ensure the role string starts with "ROLE_"
                    user.setRole(newRole.startsWith("ROLE_") ? newRole : "ROLE_" + newRole);
                    User updatedUser = userRepository.save(user);
                    return ResponseEntity.ok(new UserDto(
                            updatedUser.getId(),
                            updatedUser.getUsername(),
                            updatedUser.getRole()));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @Operation(summary = "List pending absence requests")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "List retrieved"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @GetMapping("/absences")
    public List<AbsenceRequestDto> getPendingAbsenceRequests() {
        return absenceRequestRepository.findByStatus(AbsenceStatus.PENDING).stream()
                .map(AbsenceRequestDto::new)
                .collect(Collectors.toList());
    }

    @Operation(summary = "Review absence request")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Request reviewed"),
            @ApiResponse(responseCode = "400", description = "Invalid status"),
            @ApiResponse(responseCode = "404", description = "Request not found")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @PutMapping("/absences/{id}")
    public ResponseEntity<AbsenceRequestDto> reviewAbsenceRequest(
            @PathVariable Long id,
            @RequestBody AbsenceRequestResponseDto response) {

        AbsenceRequest absenceRequest = absenceRequestRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Absence request not found"));

        try {
            AbsenceStatus status = AbsenceStatus.valueOf(response.getStatus().toUpperCase());
            absenceRequest.setStatus(status);
            absenceRequest.setAdminComment(response.getAdminComment());

            if (status == AbsenceStatus.APPROVED) {
                User user = absenceRequest.getUser();
                Meeting meeting = absenceRequest.getMeeting();

                attendanceRepository.findByUserIdAndMeetingId(user.getId(), meeting.getId())
                        .ifPresentOrElse(
                                att -> {
                                    // Update existing attendance to excused
                                    att.setStatus(AttendanceStatus.EXCUSED);
                                    attendanceRepository.save(att);
                                },
                                () -> {
                                    Attendance excusedAttendance = new Attendance();
                                    excusedAttendance.setUser(user);
                                    excusedAttendance.setMeeting(meeting);
                                    excusedAttendance.setStatus(AttendanceStatus.EXCUSED);
                                    attendanceRepository.save(excusedAttendance);
                                }
                        );
            }

            AbsenceRequest updatedRequest = absenceRequestRepository.save(absenceRequest);
            return ResponseEntity.ok(new AbsenceRequestDto(updatedRequest));
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid status");
        }
    }

    @Operation(summary = "List all absence requests")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "List retrieved"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @GetMapping("/absences/all")
    public List<AbsenceRequestDto> getAllAbsenceRequests() {
        return absenceRequestRepository.findAll().stream()
                .map(AbsenceRequestDto::new)
                .collect(Collectors.toList());
    }

    @PutMapping("/users/{id}/username")
    @Operation(summary = "Update user's username", description = "Admin can change a user's username while preserving account data")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Username updated"),
            @ApiResponse(responseCode = "404", description = "User not found"),
            @ApiResponse(responseCode = "409", description = "Username already exists")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<UserDto> updateUsername(
            @PathVariable Long id,
            @Valid @RequestBody UsernameUpdateRequest request
    ) {
        return userRepository.findById(id)
                .map(user -> {
                    if (userRepository.existsByUsername(request.getNewUsername())) {
                        throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already exists");
                    }
                    user.setUsername(request.getNewUsername());
                    User updatedUser = userRepository.save(user);
                    return ResponseEntity.ok(new UserDto(
                            updatedUser.getId(),
                            updatedUser.getUsername(),
                            updatedUser.getRole()
                    ));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/users/{id}/password")
    @Operation(summary = "Reset user's password", description = "Admin can reset a user's password")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Password reset"),
            @ApiResponse(responseCode = "404", description = "User not found")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<?> resetPassword(
            @PathVariable Long id,
            @RequestBody @Valid PasswordResetRequest request
    ) {
        return userRepository.findById(id)
                .map(user -> {
                    user.setPassword(passwordEncoder.encode(request.getNewPassword()));
                    userRepository.save(user);
                    return ResponseEntity.ok().build();
                })
                .orElse(ResponseEntity.notFound().build());
    }
}
