package com.earrings.paymentservice.exception;

/** Unknown order or unknown payment reference -> HTTP 404. */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
