package org.somtech.exception.handlers;

import io.swagger.v3.oas.annotations.media.Schema;
import org.slf4j.LoggerFactory;
import org.somtech.exception.QrGenerationException;
import org.somtech.exception.TotpNotInitializedException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.server.ResponseStatusException;
import org.slf4j.Logger;
import jakarta.servlet.http.HttpServletRequest;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

@ControllerAdvice
@Schema(
        name = "ErrorResponse",
        description = "Standard error response format"
)
public class GlobalExceptionHandler {
    private final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    public record ErrorResponse(
            @Schema(
                    description = "Timestamp of error occurrence",
                    example = "2024-02-25T14:40:00Z"
            )
            Instant timestamp,
            @Schema(
                    description = "HTTP status code",
                    example = "400"
            )
            int status,
            @Schema(
                    description = "HTTP status description",
                    example = "Bad Request"
            )
            String error,
            @Schema(
                    description = "Detailed error message",
                    example = "Validation failed on request"
            )
            String message,
            @Schema(
                    description = "Request path",
                    example = "/api/auth/login"
            )
            String path,
            @Schema(
                    description = "Validation errors (only present if 400 status)",
                    implementation = ValidationError.class
            )
            List<ValidationError> errors
    ) {
        public record ValidationError(@Schema(example = "email")String field,  @Schema(example = "Must be a valid email address")String message) {}
    }
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorResponse> handleResponseStatusException(
            ResponseStatusException ex, HttpServletRequest request) {

        HttpStatus status = HttpStatus.valueOf(ex.getStatusCode().value());
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON)
                .body(new ErrorResponse(
                        Instant.now(),
                        status.value(),
                        status.getReasonPhrase(),
                        ex.getReason(),
                        request.getRequestURI(),
                        null
                ));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidationException(
            MethodArgumentNotValidException ex, HttpServletRequest request) {

        List<ErrorResponse.ValidationError> validationErrors = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(fe -> new ErrorResponse.ValidationError(
                        fe.getField(),
                        fe.getDefaultMessage()))
                .collect(Collectors.toList());

        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse(
                        Instant.now(),
                        HttpStatus.BAD_REQUEST.value(),
                        HttpStatus.BAD_REQUEST.getReasonPhrase(),
                        "Validation failed",
                        request.getRequestURI(),
                        validationErrors
                ));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDeniedException(
            HttpServletRequest request) {

        HttpStatus status = HttpStatus.FORBIDDEN;
        return ResponseEntity.status(status)
                .body(new ErrorResponse(
                        Instant.now(),
                        status.value(),
                        status.getReasonPhrase(),
                        "Insufficient privileges",
                        request.getRequestURI(),
                        null
                ));
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthenticationException(
            HttpServletRequest request) {

        HttpStatus status = HttpStatus.UNAUTHORIZED;
        return ResponseEntity.status(status)
                .body(new ErrorResponse(
                        Instant.now(),
                        status.value(),
                        status.getReasonPhrase(),
                        "Authentication required",
                        request.getRequestURI(),
                        null
                ));
    }
    @ExceptionHandler(TotpNotInitializedException.class)
    public ResponseEntity<ErrorResponse> handleTotpNotInitializedException(
            TotpNotInitializedException ex, HttpServletRequest request) {

        HttpStatus status = HttpStatus.BAD_REQUEST;
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ErrorResponse(
                        Instant.now(),
                        status.value(),
                        status.getReasonPhrase(),
                        ex.getMessage(),
                        request.getRequestURI(),
                        null
                ));
    }

    @ExceptionHandler(QrGenerationException.class)
    public ResponseEntity<ErrorResponse> handleQrGenerationException(
            QrGenerationException ex, HttpServletRequest request) {

        HttpStatus status = HttpStatus.INTERNAL_SERVER_ERROR;
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ErrorResponse(
                        Instant.now(),
                        status.value(),
                        status.getReasonPhrase(),
                        ex.getMessage(),
                        request.getRequestURI(),
                        null
                ));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrityViolation(
            DataIntegrityViolationException ex, HttpServletRequest request) {

        String errorMessage = ex.getMostSpecificCause().getMessage();
        String userFriendlyMessage = "A database constraint was violated.";

        // Extract more specific information from error message
        if (errorMessage.contains("unique_constraint") || errorMessage.contains("Unique index") ||
                errorMessage.contains("unique constraint") || errorMessage.contains("duplicate key")) {

            if (errorMessage.contains("subteam") && errorMessage.contains("name")) {
                userFriendlyMessage = "A subteam with this name already exists.";
            } else if (errorMessage.contains("username")) {
                userFriendlyMessage = "This username is already taken.";
            } else if (errorMessage.contains("email")) {
                userFriendlyMessage = "This email address is already in use.";
            }
        }

        return ResponseEntity.status(HttpStatus.CONFLICT)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ErrorResponse(
                        Instant.now(),
                        HttpStatus.CONFLICT.value(),
                        HttpStatus.CONFLICT.getReasonPhrase(),
                        userFriendlyMessage,
                        request.getRequestURI(),
                        null
                ));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGenericException(
            Exception ex, HttpServletRequest request) {
        logger.error(String.valueOf(ex));
        StringWriter sw = new StringWriter();
        ex.printStackTrace(new PrintWriter(sw));
        String exceptionAsString = sw.toString();
        logger.error(exceptionAsString);
        HttpStatus status = HttpStatus.INTERNAL_SERVER_ERROR;
        return ResponseEntity.status(status)
                .body(new ErrorResponse(
                        Instant.now(),
                        status.value(),
                        status.getReasonPhrase(),
                        "Internal server error",
                        request.getRequestURI(),
                        null
                ));
    }
}