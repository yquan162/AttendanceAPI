package org.somtech.controller;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.somtech.dto.RoleUpdateRequest;
import org.somtech.dto.UserDto;
import org.somtech.model.User;
import org.somtech.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin")
@Tag(name = "Admin", description = "Admin endpoints")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    @Autowired
    private UserRepository userRepository;

    @SecurityRequirement(name = "Bearer Authentication")
    @GetMapping("/users")
    public List<UserDto> getAllUsers() {
        return userRepository.findAll().stream()
                .map(user -> new UserDto(user.getId(), user.getUsername(), user.getRole()))
                .collect(Collectors.toList());
    }

    @SecurityRequirement(name = "Bearer Authentication")
    @GetMapping("/users/{id}")
    public ResponseEntity<UserDto> getUser(@PathVariable Long id) {
        return userRepository.findById(id)
                .map(user -> new UserDto(user.getId(), user.getUsername(), user.getRole()))
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @SecurityRequirement(name = "Bearer Authentication")
    @DeleteMapping("/users/{id}")
    public ResponseEntity<?> deleteUser(@PathVariable Long id) {
        if (userRepository.existsById(id)) {
            userRepository.deleteById(id);
            return ResponseEntity.ok().build();
        }
        return ResponseEntity.notFound().build();
    }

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
}
