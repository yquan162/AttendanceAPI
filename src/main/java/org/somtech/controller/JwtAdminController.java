package org.somtech.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.somtech.security.JwtService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/crypto")
@Tag(
        name = "Admin - Cryptography",
        description = "JWT cryptography configuration and management"
)
@PreAuthorize("hasRole('ROLE_SYSADMIN')")
public class JwtAdminController {

    private final JwtService jwtService;

    @Autowired
    public JwtAdminController(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @GetMapping("/jwt-info")
    @Operation(
            summary = "Get JWT configuration info",
            description = "Returns information about the JWT configuration (algorithm, keys, etc.)",
            tags = {"Admin - Cryptography"}
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "JWT configuration information",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = """
                                    {
                                      "algorithm": "RS512",
                                      "keySize": 4096,
                                      "keyDirectory": "/path/to/keys",
                                      "privateKeyExists": true,
                                      "publicKeyExists": true,
                                      "privateKeyLastModified": "2024-02-28T15:30:45Z",
                                      "publicKeyLastModified": "2024-02-28T15:30:45Z"
                                    }"""
                            )
                    )
            )
    })
    @SecurityRequirement(name = "Bearer Authentication")
    public ResponseEntity<Map<String, Object>> getJwtInfo() {
        Map<String, Object> info = new HashMap<>();

        // Add basic configuration info
        info.put("algorithm", jwtService.getAlgorithm());
        info.put("keySize", jwtService.getKeySize());
        info.put("keyDirectory", jwtService.getKeyDirectory());

        // Check key file existence and metadata
        Path keyDir = Paths.get(jwtService.getKeyDirectory());
        Path privateKeyPath = keyDir.resolve("jwt_private.key");
        Path publicKeyPath = keyDir.resolve("jwt_public.key");

        File privateKeyFile = privateKeyPath.toFile();
        File publicKeyFile = publicKeyPath.toFile();

        info.put("privateKeyExists", privateKeyFile.exists());
        info.put("publicKeyExists", publicKeyFile.exists());

        if (privateKeyFile.exists()) {
            info.put("privateKeyLastModified", Instant.ofEpochMilli(privateKeyFile.lastModified()));
            info.put("privateKeySize", privateKeyFile.length());
        }

        if (publicKeyFile.exists()) {
            info.put("publicKeyLastModified", Instant.ofEpochMilli(publicKeyFile.lastModified()));
            info.put("publicKeySize", publicKeyFile.length());
        }

        return ResponseEntity.ok(info);
    }
}