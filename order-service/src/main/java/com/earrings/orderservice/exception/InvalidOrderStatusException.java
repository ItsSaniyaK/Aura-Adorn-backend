package com.earrings.orderservice.exception;

/**
 * An unknown status name, or an impossible transition such as
 * SUCCESS -> CREATED -> HTTP 400.
 */
public class InvalidOrderStatusException extends RuntimeException {

    public InvalidOrderStatusException(String message) {
        super(message);
    }
}
