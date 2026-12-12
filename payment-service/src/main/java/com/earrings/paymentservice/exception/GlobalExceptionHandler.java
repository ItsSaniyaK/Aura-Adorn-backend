package com.earrings.paymentservice.exception;

import com.earrings.paymentservice.dto.ApiResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.client.RestClientException;

import java.util.stream.Collectors;

/**
 *   400 BadRequest   missing fields, order already paid
 *   401 Unauthorized  not signed in                     (Spring Security)
 *   403 Forbidden     the payment is not yours
 *   404 NotFound      unknown order or payment reference
 *   502 BadGateway    Razorpay unreachable or unconfigured
 *   500 InternalServerError  anything unexpected
 *
 * A failed SIGNATURE is deliberately NOT an exception. It is a normal
 * business outcome: POST /api/payment/verify answers 200 with
 * verified=false and result=0, having already marked the order FAILED.
 * Returning 4xx there would make a declined card look like a bug.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotFound(ResourceNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error(ex.getMessage(), "NotFound"));
    }

    @ExceptionHandler(PaymentAccessDeniedException.class)
    public ResponseEntity<ApiResponse<Void>> handleDenied(PaymentAccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ApiResponse.error(ex.getMessage(), "Forbidden"));
    }

    @ExceptionHandler(OrderNotPayableException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotPayable(OrderNotPayableException ex) {
        return ResponseEntity.badRequest()
                .body(ApiResponse.error(ex.getMessage(), "BadRequest"));
    }

    @ExceptionHandler(PaymentGatewayException.class)
    public ResponseEntity<ApiResponse<Void>> handleGateway(PaymentGatewayException ex) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(ApiResponse.error(ex.getMessage(), "BadGateway"));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getDefaultMessage() == null
                        ? error.getField()
                        : error.getDefaultMessage())
                .collect(Collectors.joining(" "));
        if (message.isBlank()) {
            message = "Some of the details you entered are not valid.";
        }
        return ResponseEntity.badRequest()
                .body(ApiResponse.error(message, "BadRequest"));
    }

    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class
    })
    public ResponseEntity<ApiResponse<Void>> handleMalformed(Exception ex) {
        return ResponseEntity.badRequest()
                .body(ApiResponse.error("The request could not be understood. Please check your input.", "BadRequest"));
    }

    @ExceptionHandler(RestClientException.class)
    public ResponseEntity<ApiResponse<Void>> handleUpstream(RestClientException ex) {
        log.error("Could not reach the payment gateway", ex);
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(ApiResponse.error("Payments are unavailable right now. Please try again shortly.", "BadGateway"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpected(Exception ex) {
        log.error("Unexpected error in payment-service", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Something went wrong. Please try again.", "InternalServerError"));
    }
}
