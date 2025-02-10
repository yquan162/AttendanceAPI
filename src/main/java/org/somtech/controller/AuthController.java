package org.somtech.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import com.google.common.util.concurrent.RateLimiter;
import org.apache.commons.logging.LogFactory;
import org.somtech.config.RegistrationConfig;
import org.somtech.dto.*;
import org.somtech.model.AuthRequest;
import org.somtech.model.AuthResponse;
import org.somtech.model.RegisterRequest;
import org.somtech.model.User;
import org.somtech.security.CustomUserDetailsService;
import org.somtech.security.JwtService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.apache.commons.logging.Log;

import java.util.Map;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/auth")
@Tag(
        name = "Authentication",
        description = "User registration and JWT token generation"
)
public class AuthController {
    private final Log logger = LogFactory.getLog(AuthController.class);

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private CustomUserDetailsService customUserDetailsService;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private final RegistrationConfig registrationConfig;

    private final RateLimiter loginRateLimiter;

    private final RateLimiter registrationRateLimiter;

    @Autowired
    public AuthController(
            RegistrationConfig registrationConfig,
            @Qualifier("loginRateLimiter") RateLimiter loginRateLimiter,
            @Qualifier("registrationRateLimiter") RateLimiter registrationRateLimiter
    ){
        this.registrationConfig = registrationConfig;
        this.loginRateLimiter = loginRateLimiter;
        this.registrationRateLimiter = registrationRateLimiter;
    };

    // Register Endpoint
    @PostMapping("/register")
    @Operation(
            summary = "Register new user",
            description = "Create new user account (when registration is enabled)",
            tags = {"Authentication"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "User created successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = UserDto.class),
                            examples = @ExampleObject(
                                    value = "{\"id\": 1, \"username\": \"newuser\", \"role\": \"ROLE_USER\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "Registration disabled",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"message\": \"User registration is currently disabled\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Username conflict",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Conflict\", \"message\": \"Username already exists\"}"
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
    public ResponseEntity<?> registerUser(@Valid @RequestBody RegisterRequest request) {
        registrationRateLimiter.acquire();
        boolean result = registrationRateLimiter.tryAcquire(1, 50, TimeUnit.MILLISECONDS);
        if (!result) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
        }
        if (!registrationConfig.isEnabled()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "User registration is currently disabled"));
        }

        if (customUserDetailsService.userExists(request.getUsername())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username exists");
        }

        User savedUser = customUserDetailsService.saveUser(
                request.getUsername(),
                request.getPassword(),
                "ROLE_USER"
        );

        return ResponseEntity.ok(new UserDto(
                savedUser.getId(),
                savedUser.getUsername(),
                savedUser.getRole()
        ));
    }


    @Operation(
            summary = "Authenticate user",
            description = "Generate JWT token for authenticated users",
            tags = {"Authentication"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Authentication successful",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = AuthResponse.class),
                            examples = @ExampleObject(
                                    value = "{\"token\": \"eyJhbGci...\", \"type\": \"Bearer\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid request format",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Bad Request\", \"message\": \"Validation failed\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Invalid credentials",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Unauthorized\", \"message\": \"Invalid credentials\"}" // Matches actual message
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
        @PostMapping("/login")
        public AuthResponse login(@Valid @RequestBody AuthRequest request,
            HttpServletRequest servletRequest){

            loginRateLimiter.acquire();
            boolean result = loginRateLimiter.tryAcquire(2, 50, TimeUnit.MILLISECONDS);
            if (!result) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
            }
            try {
                authenticationManager.authenticate(
                        new UsernamePasswordAuthenticationToken(
                                request.getUsername(),
                                request.getPassword()
                        )
                );
                return new AuthResponse(jwtService.generateToken(request.getUsername()));
            } catch (BadCredentialsException e) {
                logger.warn(String.format("Failed login attempt for user: %s", request.getUsername()));
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
            }
        }
    }
