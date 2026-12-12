package com.earrings.orderservice.exception;

/** The caller is asking for an order that is not theirs -> HTTP 403. */
public class OrderAccessDeniedException extends RuntimeException {

    public OrderAccessDeniedException(String message) {
        super(message);
    }
}
