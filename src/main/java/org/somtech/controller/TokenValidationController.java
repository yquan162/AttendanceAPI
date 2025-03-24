package org.somtech.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.somtech.model.entity.User;
import org.somtech.model.request.TokenValidationRequest;
import org.somtech.model.response.TokenValidationResponse;
import org.somtech.repository.UserRepository;
import org.somtech.security.service.JwtService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Date;

@RestController
@RequestMapping("/api/auth")
@Tag(
        name = "Authentication",
        description = "User registration, login, and token management"
)
public class TokenValidationController {

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserRepository userRepository;

    @Operation(
            summary = "Validate JWT token",
            description = "Validates a JWT token and returns information about its validity and associated user",
            tags = {"Authentication"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Token validation information with user found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = TokenValidationResponse.class),
                            examples = @ExampleObject(
                                    value = """
                                    {
                                      "valid": true,
                                      "userFound": true,
                                      "userId": 123,
                                      "username": "john.doe",
                                      "role": "ROLE_USER",
                                      "email": "john.doe@example.com",
                                      "realName": "John Doe",
                                      "expiresAt": "2024-03-01T15:30:45Z",
                                      "issuedAt": "2024-02-29T15:30:45Z",
                                      "timeToLive": 3600,
                                      "timeRemaining": 1800
                                    }"""
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "200",
                    description = "Valid token but no user found",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = """
                                    {
                                      "valid": true,
                                      "userFound": false,
                                      "username": "john.doe",
                                      "error": "Token is valid but no matching user found in the system",
                                      "expiresAt": "2024-03-01T15:30:45Z",
                                      "issuedAt": "2024-02-29T15:30:45Z",
                                      "timeToLive": 3600,
                                      "timeRemaining": 1800
                                    }"""
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "200",
                    description = "Invalid token response",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = """
                                    {
                                      "valid": false,
                                      "error": "Token has expired",
                                      "expiresAt": "2024-02-29T14:30:45Z",
                                      "issuedAt": "2024-02-29T13:30:45Z"
                                    }"""
                            )
                    )
            )
    })
    @PostMapping("/validate")
    public ResponseEntity<TokenValidationResponse> validateToken(@RequestBody TokenValidationRequest request) {
        String token = request.getToken();

        // Handle empty token
        if (token == null || token.isBlank()) {
            return ResponseEntity.ok(new TokenValidationResponse.Builder()
                    .valid(false)
                    .error("Token is required")
                    .build());
        }

        try {
            // Extract basic claims and build response, catch any exceptions
            String username;
            Date issuedAt = null;
            Date expiration = null;
            boolean isValid = false;

            try {
                // Extract basic claims
                username = jwtService.extractUsername(token);
                issuedAt = jwtService.extractClaim(token, claims -> claims.getIssuedAt());
                expiration = jwtService.extractExpiration(token);

                // Validate token against username
                isValid = jwtService.validateToken(token, username);
            } catch (Exception e) {
                // Token parsing failed - return a response with error details
                return ResponseEntity.ok(new TokenValidationResponse.Builder()
                        .valid(false)
                        .error("Invalid token format: " + e.getMessage())
                        .build());
            }

            // Build response with basic token information
            TokenValidationResponse.Builder responseBuilder = new TokenValidationResponse.Builder()
                    .valid(isValid)
                    .issuedAt(issuedAt)
                    .expiresAt(expiration);

            // Calculate time remaining and total TTL if we have the dates
            if (issuedAt != null && expiration != null) {
                long timeToLive = (expiration.getTime() - issuedAt.getTime()) / 1000; // in seconds
                long timeRemaining = Math.max(0, (expiration.getTime() - System.currentTimeMillis()) / 1000); // in seconds

                responseBuilder.timeToLive(timeToLive)
                        .timeRemaining(timeRemaining);
            }

            // If token is valid, fetch user information
            if (isValid) {
                var userOptional = userRepository.findByUsername(username);
                if (userOptional.isPresent()) {
                    User user = userOptional.get();
                    responseBuilder.username(user.getUsername())
                            .userId(user.getId())
                            .role(user.getRole())
                            .email(user.getEmail())
                            .realName(user.getRealName())
                            .userFound(true);
                } else {
                    // Token is valid but no matching user found
                    responseBuilder.username(username)
                            .userFound(false)
                            .error("Token is valid but no matching user found in the system");
                }
            } else {
                responseBuilder.error("Token is invalid or expired");
            }

            // Always return 200 OK with validation details - don't use error status codes for valid business responses
            return ResponseEntity.ok(responseBuilder.build());

        } catch (Exception e) {
            // Unexpected error - return user-friendly message
            TokenValidationResponse response = new TokenValidationResponse.Builder()
                    .valid(false)
                    .error("Failed to validate token: " + e.getMessage())
                    .build();

            return ResponseEntity.ok(response);
        }
    }
}