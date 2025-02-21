package org.somtech.model.enumerated;

public enum SubtaskStatus {
    TODO,
    IN_PROGRESS,
    DONE;

    @Override
    public String toString() {
        return name();
    }
}