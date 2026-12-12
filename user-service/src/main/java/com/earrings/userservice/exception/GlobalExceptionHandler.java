package com.earrings.userservice.exception;

import com.earrings.userservice.dto.ApiResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;

import java.util.stream.Collectors;

/**
 * Turns every exception into the same JSON envelope so the frontend only
 * has to understand one error format.
 *
 *  400  BadRequest            -- validation failed / malformed body
 *  403  Forbidden             -- valid session, wrong account
 *  404  NotFound              -- entity missing
 *  409  Conflict              -- duplicate email
 *  500  InternalServerError   -- anything unexpected
 *
 * IMPORTANT: messages returned to the client are always human-readable
 * and never contain SQL, stack traces or class names. The real cause is
 * logged on the server only.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotFound(ResourceNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error(ex.getMessage(), "NotFound"));
    }

    @ExceptionHandler(DuplicateEmailException.class)
    public ResponseEntity<ApiResponse<Void>> handleDuplicate(DuplicateEmailException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiResponse.error(ex.getMessage(), "Conflict"));
    }

    @ExceptionHandler(InvalidRoleException.class)
    public ResponseEntity<ApiResponse<Void>> handleInvalidRole(InvalidRoleException ex) {
        return ResponseEntity.badRequest()
                .body(ApiResponse.error(ex.getMessage(), "BadRequest"));
    }

    @ExceptionHandler(UserAccessDeniedException.class)
    public ResponseEntity<ApiResponse<Void>> handleAccessDenied(UserAccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ApiResponse.error(ex.getMessage(), "Forbidden"));
    }

    /** @Valid failures on a request body. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(this::describe)
                .collect(Collectors.joining(" "));
        if (message.isBlank()) {
            message = "Some of the details you entered are not valid.";
        }
        return ResponseEntity.badRequest()
                .body(ApiResponse.error(message, "BadRequest"));
    }

    private String describe(FieldError error) {
        return error.getDefaultMessage() == null ? error.getField() : error.getDefaultMessage();
    }

    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class
    })
    public ResponseEntity<ApiResponse<Void>> handleMalformed(Exception ex) {
        return ResponseEntity.badRequest()
                .body(ApiResponse.error("The request could not be understood. Please check your input.", "BadRequest"));
    }

    @ExceptionHandler(NoHandlerFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNoHandler(NoHandlerFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error("The requested endpoint does not exist.", "NotFound"));
    }

    /**
     * The UNIQUE index on `users.email` is the authoritative guard against
     * duplicate registrations. If two requests race past the service-level
     * check, the loser lands here and still gets a clean 409.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleIntegrity(DataIntegrityViolationException ex) {
        log.warn("Database constraint violated: {}", ex.getMostSpecificCause().getMessage());
        String message = ex.getMostSpecificCause().getMessage() != null
                && ex.getMostSpecificCause().getMessage().toLowerCase().contains("email")
                ? "An account with this email already exists."
                : "That operation conflicts with existing data.";
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiResponse.error(message, "Conflict"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpected(Exception ex) {
        log.error("Unexpected error in user-service", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Something went wrong. Please try again.", "InternalServerError"));
    }
}
