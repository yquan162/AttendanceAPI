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
            @ApiResponse(responseCode = "401",
                    description = "Unauthorized",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Unauthorized\", \"message\": null}"
                            )
                    )
            ),
            @ApiResponse(responseCode = "403",
                    description = "Insufficient privileges",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Insufficient privileges\", \"message\": null}"
                            )
                    )
            )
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
            @ApiResponse(responseCode = "401",
                    description = "Unauthorized",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Unauthorized\", \"message\": null}"
                            )
                    )
            ),
            @ApiResponse(responseCode = "403",
                    description = "Insufficient privileges",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Insufficient privileges\", \"message\": null}"
                            )
                    )
            ),
            @ApiResponse(responseCode = "404",
                    description = "User not found",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"User not found\", \"message\": null}"
                            )
                    )
            )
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
            @ApiResponse(responseCode = "401",
                    description = "Unauthorized",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Unauthorized\", \"message\": null}"
                            )
                    )
            ),
            @ApiResponse(responseCode = "403",
                    description = "Insufficient privileges",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Insufficient privileges\", \"message\": null}"
                            )
                    )
            ),
            @ApiResponse(responseCode = "404",
                    description = "User not found",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"User not found\", \"message\": null}"
                            )
                    )
            )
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

    @PutMapping("/users/{id}/role")
    @Operation(
            summary = "Update user role",
            description = "Modify user privileges (ADMIN/USER)",
            tags = {"Admin"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Role updated successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = UserDto.class),
                            examples = @ExampleObject(
                                    value = "{\"id\": 1, \"username\": \"admin\", \"role\": \"ROLE_ADMIN\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid role specified",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Bad Request\", \"message\": \"Invalid role specified\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "User not found",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Not Found\", \"message\": \"User not found\"}"
                            )
                    )
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<UserDto> updateUserRole(@PathVariable Long id, @RequestBody RoleUpdateRequest roleUpdateRequest) {
        String newRole = roleUpdateRequest.getNewRole();
        if (!List.of("USER", "ADMIN").contains(newRole)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid role. Valid values: USER, ADMIN"
            );
        }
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

    @GetMapping("/absences")
    @Operation(
            summary = "List pending absence requests",
            description = "Retrieve unprocessed absence requests",
            tags = {"Admin"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Pending requests",
                    content = @Content(
                            mediaType = "application/json",
                            array = @ArraySchema(schema = @Schema(implementation = AbsenceRequestDto.class))
                    )
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public List<AbsenceRequestDto> getPendingAbsenceRequests() {
        return absenceRequestRepository.findByStatus(AbsenceStatus.PENDING).stream()
                .map(AbsenceRequestDto::new)
                .collect(Collectors.toList());
    }

    @PutMapping("/absences/{id}")
    @Operation(
            summary = "Process absence request",
            description = "Approve/deny absence requests",
            tags = {"Admin"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Request updated",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = AbsenceRequestDto.class),
                            examples = @ExampleObject(
                                    value = """
                {
                    "id":1,
                    "status":"APPROVED",
                    "adminComment":"Approved for medical reasons"
                }"""
                            )
                    )
            ),
            @ApiResponse(responseCode = "400",
                    description = "Invalid status",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Invalid status\", \"message\": null}"
                            )
                    )
            ),
            @ApiResponse(responseCode = "404",
                    description = "Request not found",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Request not found\", \"message\": null}"
                            )
                    )
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<AbsenceRequestDto> reviewAbsenceRequest(
            @Parameter(description = "Absence Request ID", example = "1")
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

    @GetMapping("/absences/all")
    @Operation(
            summary = "List all absence requests",
            description = "Retrieve complete history of absence requests",
            tags = {"Admin"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "All requests",
                    content = @Content(
                            mediaType = "application/json",
                            array = @ArraySchema(schema = @Schema(implementation = AbsenceRequestDto.class))
                    )
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public List<AbsenceRequestDto> getAllAbsenceRequests() {
        return absenceRequestRepository.findAll().stream()
                .map(AbsenceRequestDto::new)
                .collect(Collectors.toList());
    }

    @PutMapping("/users/{id}/username")
    @Operation(
            summary = "Update username",
            description = "Change user's login identifier",
            tags = {"Admin"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Username updated",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = UserDto.class),
                            examples = @ExampleObject(
                                    value = "{\"id\":1,\"username\":\"new_username\",\"role\":\"USER\"}"
                            )
                    )
            ),
            @ApiResponse(responseCode = "409", description = "Username exists")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<UserDto> updateUsername(
            @Parameter(description = "User ID", example = "1")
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
    @Operation(
            summary = "Reset password",
            description = "Force-set user password",
            tags = {"Admin"}
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Password updated"),
            @ApiResponse(responseCode = "404",
                    description = "User not found",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"User not found\", \"message\": null}"
                            )
                    )
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<?> resetPassword(
            @Parameter(description = "User ID", example = "1")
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
