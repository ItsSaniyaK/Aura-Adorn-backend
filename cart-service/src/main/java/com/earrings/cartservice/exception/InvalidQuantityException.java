package com.earrings.cartservice.exception;

/** Quantity of zero, negative, or above the per-item cap -> HTTP 400. */
public class InvalidQuantityException extends RuntimeException {

    public InvalidQuantityException(String message) {
        super(message);
    }
}
