package org.somtech.model.request;

import org.somtech.model.enumerated.SubtaskStatus;

public record UpdateSubtaskStatusRequest(
        SubtaskStatus status
) {
}