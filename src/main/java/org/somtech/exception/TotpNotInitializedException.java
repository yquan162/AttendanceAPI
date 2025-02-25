package org.somtech.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.BAD_REQUEST)
public class TotpNotInitializedException extends RuntimeException {
    public TotpNotInitializedException(String message) {
        super(message);
    }
}