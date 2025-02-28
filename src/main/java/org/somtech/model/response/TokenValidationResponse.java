package org.somtech.model.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Date;

/**
 * Response object for JWT token validation.
 * Contains information about token validity, user details (if valid),
 * and expiration time information.
 */
@JsonInclude(JsonInclude.Include.NON_NULL) // Only include non-null fields in JSON
@Schema(description = "JWT token validation response")
public class TokenValidationResponse {

    @Schema(description = "Whether the token is valid", example = "true")
    private final boolean valid;

    @Schema(description = "Whether a matching user was found", example = "true")
    private final Boolean userFound;

    @Schema(description = "User ID associated with the token", example = "123")
    private final Long userId;

    @Schema(description = "Username associated with the token", example = "john.doe")
    private final String username;

    @Schema(description = "User role from the token", example = "ROLE_USER")
    private final String role;

    @Schema(description = "User email", example = "john.doe@example.com")
    private final String email;

    @Schema(description = "User's real name", example = "John Doe")
    private final String realName;

    @Schema(description = "When the token was issued", example = "2024-02-29T12:00:00Z")
    private final Date issuedAt;

    @Schema(description = "When the token expires", example = "2024-02-29T13:00:00Z")
    private final Date expiresAt;

    @Schema(description = "Total lifetime of token in seconds", example = "3600")
    private final Long timeToLive;

    @Schema(description = "Seconds remaining until token expires", example = "1800")
    private final Long timeRemaining;

    @Schema(description = "Error message if validation failed", example = "Token has expired")
    private final String error;

    private TokenValidationResponse(Builder builder) {
        this.valid = builder.valid;
        this.userFound = builder.userFound;
        this.userId = builder.userId;
        this.username = builder.username;
        this.role = builder.role;
        this.email = builder.email;
        this.realName = builder.realName;
        this.issuedAt = builder.issuedAt;
        this.expiresAt = builder.expiresAt;
        this.timeToLive = builder.timeToLive;
        this.timeRemaining = builder.timeRemaining;
        this.error = builder.error;
    }

    // Getters
    public boolean isValid() { return valid; }
    public Boolean getUserFound() { return userFound; }
    public Long getUserId() { return userId; }
    public String getUsername() { return username; }
    public String getRole() { return role; }
    public String getEmail() { return email; }
    public String getRealName() { return realName; }
    public Date getIssuedAt() { return issuedAt; }
    public Date getExpiresAt() { return expiresAt; }
    public Long getTimeToLive() { return timeToLive; }
    public Long getTimeRemaining() { return timeRemaining; }
    public String getError() { return error; }

    /**
     * Builder for TokenValidationResponse.
     * Uses the builder pattern to create immutable response objects.
     */
    public static class Builder {
        private boolean valid;
        private Boolean userFound;
        private Long userId;
        private String username;
        private String role;
        private String email;
        private String realName;
        private Date issuedAt;
        private Date expiresAt;
        private Long timeToLive;
        private Long timeRemaining;
        private String error;

        public Builder valid(boolean valid) {
            this.valid = valid;
            return this;
        }

        public Builder userFound(boolean userFound) {
            this.userFound = userFound;
            return this;
        }

        public Builder userId(Long userId) {
            this.userId = userId;
            return this;
        }

        public Builder username(String username) {
            this.username = username;
            return this;
        }

        public Builder role(String role) {
            this.role = role;
            return this;
        }

        public Builder email(String email) {
            this.email = email;
            return this;
        }

        public Builder realName(String realName) {
            this.realName = realName;
            return this;
        }

        public Builder issuedAt(Date issuedAt) {
            this.issuedAt = issuedAt;
            return this;
        }

        public Builder expiresAt(Date expiresAt) {
            this.expiresAt = expiresAt;
            return this;
        }

        public Builder timeToLive(Long timeToLive) {
            this.timeToLive = timeToLive;
            return this;
        }

        public Builder timeRemaining(Long timeRemaining) {
            this.timeRemaining = timeRemaining;
            return this;
        }

        public Builder error(String error) {
            this.error = error;
            return this;
        }

        public TokenValidationResponse build() {
            return new TokenValidationResponse(this);
        }
    }
}