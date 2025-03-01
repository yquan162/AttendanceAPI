package org.somtech.model.request;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDateTime;

public record SubtaskRequest(
        @NotBlank(message = "Title is required")
        String title,

        String description,

        @Future(message = "Due date must be in the future")
        LocalDateTime dueDate
) {
}
