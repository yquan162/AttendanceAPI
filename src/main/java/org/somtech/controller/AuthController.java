package org.somtech.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import com.google.common.util.concurrent.RateLimiter;
import org.apache.commons.logging.LogFactory;
import org.somtech.config.RegistrationConfig;
import org.somtech.dto.*;
import org.somtech.exception.handlers.GlobalExceptionHandler;
import org.somtech.exception.QrGenerationException;
import org.somtech.exception.TotpNotInitializedException;
import org.somtech.model.entity.RefreshToken;
import org.somtech.model.entity.User;
import org.somtech.model.request.*;
import org.somtech.model.response.AuthResponse;
import org.somtech.model.response.TotpSetupResponse;
import org.somtech.repository.RegistrationConfigRepository;
import org.somtech.repository.UserRepository;
import org.somtech.security.service.*;
import org.somtech.util.QrCodeGenerator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.apache.commons.logging.Log;

import java.util.Map;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/auth")
@Tag(
        name = "Authentication",
        description = "User registration, login, and token management"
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
    private RefreshTokenService refreshTokenService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TotpService totpService;

    private final RateLimiter loginRateLimiter;

    private final RateLimiter registrationRateLimiter;

    private final RateLimiter passwordResetRateLimiter;

    private final RateLimiter refreshTokenRateLimiter;

    private final PasswordResetService passwordResetService;

    private final CacheService cacheService;

    @Autowired
    private final RegistrationConfigRepository registrationConfigRepository;

    @Autowired
    public AuthController(
            @Qualifier("loginRateLimiter") RateLimiter loginRateLimiter,
            @Qualifier("registrationRateLimiter") RateLimiter registrationRateLimiter,
            @Qualifier("passwordResetRequestRateLimiter") RateLimiter passwordResetRateLimiter,
            @Qualifier("refreshTokenRateLimiter") RateLimiter refreshTokenRateLimiter,
            PasswordResetService passwordResetService,
            RegistrationConfigRepository registrationConfigRepository,
            CacheService cacheService
    ){
        this.loginRateLimiter = loginRateLimiter;
        this.registrationRateLimiter = registrationRateLimiter;
        this.passwordResetRateLimiter = passwordResetRateLimiter;
        this.refreshTokenRateLimiter = refreshTokenRateLimiter;
        this.passwordResetService = passwordResetService;
        this.registrationConfigRepository = registrationConfigRepository;
        this.cacheService = cacheService;
    }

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
        boolean registrationEnabled = registrationConfigRepository.findById(1L)
                .map(RegistrationConfig::isEnabled)
                .orElse(true); // Default to enabled if not found

        if (!registrationEnabled) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "User registration is currently disabled");
        }

        if (customUserDetailsService.userExists(request.getUsername())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username exists");
        }
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already exists");
        }
        User savedUser = customUserDetailsService.saveUser(
                request.getUsername(),
                request.getPassword(),
                "ROLE_USER",
                request.getEmail()
        );

        return ResponseEntity.ok(new UserDto(
                savedUser.getId(),
                savedUser.getUsername(),
                savedUser.getRole()
        ));
    }

    @Operation(
            summary = "Authenticate user",
            description = "Generate JWT access and refresh tokens for authenticated users",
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
                                    name = "success",
                                    value = """
                {
                    "accessToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
                    "refreshToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
                    "tokenType": "Bearer",
                    "expiresIn": 14400
                }"""
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid request format",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "validation_error",
                                    value = """
                {
                    "timestamp": "2024-02-25T14:30:45Z",
                    "status": 400,
                    "error": "Bad Request",
                    "message": "Validation failed",
                    "path": "/api/auth/login",
                    "errors": [
                        {"field": "username", "message": "Username is required"},
                        {"field": "password", "message": "Password must be at least 8 characters"}
                    ]
                }"""
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Invalid credentials",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "invalid_credentials",
                                    value = """
                {
                    "timestamp": "2024-02-25T14:32:18Z",
                    "status": 401,
                    "error": "Unauthorized",
                    "message": "Invalid credentials",
                    "path": "/api/auth/login"
                }"""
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

            // Generate access token
            String accessToken = jwtService.generateAccessToken(request.getUsername());

            // Generate refresh token
            String clientIp = refreshTokenService.getClientIp(servletRequest);
            RefreshToken refreshToken = refreshTokenService.createRefreshToken(request.getUsername(), clientIp);

            return new AuthResponse(
                    accessToken,
                    refreshToken.getToken(),
                    jwtService.getAccessTokenExpirationTime()
            );
        } catch (BadCredentialsException e) {
            logger.warn(String.format("Failed login attempt for user: %s", request.getUsername()));
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        }
    }

    @Operation(
            summary = "Refresh access token",
            description = "Obtain a new access token using a valid refresh token",
            tags = {"Authentication"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Token refreshed successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = AuthResponse.class),
                            examples = @ExampleObject(
                                    value = """
                {
                    "accessToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
                    "refreshToken": "NEW_REFRESH_TOKEN",
                    "tokenType": "Bearer",
                    "expiresIn": 14400
                }"""
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid request format",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Bad Request\", \"message\": \"Refresh token is required\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Invalid or expired refresh token",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"error\": \"Unauthorized\", \"message\": \"Invalid refresh token\"}"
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
    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refreshToken(
            @Valid @RequestBody RefreshTokenRequest request,
            HttpServletRequest servletRequest) {

        // Apply rate limiting
        refreshTokenRateLimiter.acquire();
        boolean result = refreshTokenRateLimiter.tryAcquire(1, 50, TimeUnit.MILLISECONDS);
        if (!result) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
        }

        // Extract IP address
        String clientIp = refreshTokenService.getClientIp(servletRequest);

        // Validate refresh token and get username and rotation need
        Map<String, Object> validationResult = refreshTokenService.validateRefreshToken(request.getRefreshToken(), clientIp);
        String username = (String) validationResult.get("username");
        boolean needsRotation = (boolean) validationResult.get("needsRotation");

        // Generate new access token
        String accessToken = jwtService.generateAccessToken(username);

        // Check if token rotation is needed
        String refreshToken = request.getRefreshToken(); // Default to using existing token

        if (needsRotation) {
            // Only generate new refresh token if rotation is needed
            RefreshToken newRefreshToken = refreshTokenService.createRefreshToken(username, clientIp);
            refreshToken = newRefreshToken.getToken();
            logger.info("Generated new refresh token due to rotation policy");
        } else {
            logger.info("Reusing existing refresh token as it still has sufficient lifetime");
        }

        // Return the tokens (either new or existing refresh token)
        AuthResponse response = new AuthResponse(
                accessToken,
                refreshToken,
                jwtService.getAccessTokenExpirationTime()
        );

        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Revoke refresh token",
            description = "Invalidate a refresh token (logout)",
            tags = {"Authentication"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Token revoked successfully"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid request format"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Refresh token not found"
            )
    })
    @PostMapping("/logout")
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<Void> logout(
            @Valid @RequestBody RefreshTokenRequest request,
            HttpServletRequest servletRequest) {

        String clientIp = refreshTokenService.getClientIp(servletRequest);
        refreshTokenService.revokeRefreshToken(request.getRefreshToken(), clientIp);

        return ResponseEntity.ok().build();
    }

    @PostMapping("/totp/setup")
    @Operation(summary = "Initiate TOTP setup")
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<TotpSetupResponse> setupTotp(@AuthenticationPrincipal UserDetails userDetails) {
        User user = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        String secret = totpService.generateNewSecret();
        user.setTotpSecret(totpService.encryptSecret(secret));
        userRepository.save(user);

        String otpAuthUri = totpService.generateOtpAuthUri(secret, user.getUsername());

        try {
            // Generate QR code from the OTPAuth URI directly
            String qrCodeImage = QrCodeGenerator.generateQRCodeImage(
                    otpAuthUri,  // Use the OTPAuth URI here
                    256,
                    256
            );

            return ResponseEntity.ok(new TotpSetupResponse(
                    secret,
                    qrCodeImage,
                    otpAuthUri  // Return the OTPAuth URI for manual entry
            ));
        } catch (Exception e) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Failed to generate QR code: " + e.getMessage()
            );
        }
    }

    @PostMapping("/totp/verify")
    @Operation(summary = "Verify TOTP setup")
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<?> verifyTotp(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody TotpVerificationRequest request) {

        User user = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        if (user.getTotpSecret() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "TOTP not initialized");
        }

        if (totpService.validateCode(user.getTotpSecret(), request.code())) {
            user.setTotpEnabled(true);
            userRepository.save(user);
            cacheService.evictCacheEntry("userProfile", user.getId().toString());
            return ResponseEntity.ok().build();
        }

        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid TOTP code");
    }

    @PostMapping("/password-reset")
    @Operation(summary = "Reset password with TOTP")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Password reset successful"),
            @ApiResponse(responseCode = "400", description = "Invalid TOTP code"),
            @ApiResponse(responseCode = "429", description = "Too many attempts")
    })
    public ResponseEntity<?> resetPasswordWithTotp(
            @Valid @RequestBody TotpPasswordResetRequest request
    ) {
        passwordResetService.resetPasswordWithTotp(
                request.getUsername(),
                request.getTotpCode(),
                request.getNewPassword()
        );
        return ResponseEntity.ok().build();
    }

    @GetMapping(value = "/totp/qr", produces = MediaType.IMAGE_PNG_VALUE)
    @Operation(summary = "Get TOTP QR code as PNG")
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "TOTP QR code image",
                    content = @Content(mediaType = MediaType.IMAGE_PNG_VALUE)
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "TOTP not initialized",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = GlobalExceptionHandler.ErrorResponse.class)
                    )
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<byte[]> getTotpQRCode(
            @AuthenticationPrincipal UserDetails userDetails) {

        User user = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        if (user.getTotpSecret() == null || user.getTotpSecret().isEmpty()) {
            // Change to use a custom exception instead of ResponseStatusException
            throw new TotpNotInitializedException("TOTP not initialized");
        }

        try {
            String otpAuthUri = totpService.generateOtpAuthUri(totpService.decryptSecret(user.getTotpSecret()), user.getUsername());
            byte[] qrCodeBytes = QrCodeGenerator.generateQRCodeImageBytes(otpAuthUri, 256, 256);

            return ResponseEntity.ok()
                    .contentType(MediaType.IMAGE_PNG)
                    .body(qrCodeBytes);
        } catch (Exception e) {
            logger.error("Failed to generate QR code", e);
            throw new QrGenerationException("Failed to generate QR code");
        }
    }
}

