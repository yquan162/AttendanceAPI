package org.somtech.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
public class QrGenerationException extends RuntimeException {
    public QrGenerationException(String message) {
        super(message);
    }
}