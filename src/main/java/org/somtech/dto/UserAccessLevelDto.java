package org.somtech.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Data transfer object for user access level information")
public class UserAccessLevelDto {
    @Schema(description = "User ID", example = "42")
    private Long userId;

    @Schema(description = "Username", example = "john.doe")
    private String username;

    @Schema(description = "User's real name", example = "John Doe")
    private String realName;

    @Schema(description = "User's email", example = "john.doe@example.com")
    private String email;

    @Schema(description = "Access level number (lower = higher access)", example = "2")
    private Integer level;

    @Schema(description = "Access level name", example = "TEAM_LEAD")
    private String levelName;

    @Schema(description = "Username of admin who granted the access", example = "admin")
    private String grantedBy;

    @Schema(description = "When the access was granted", example = "2023-01-15T14:30:45.123Z")
    private LocalDateTime grantedAt;
}