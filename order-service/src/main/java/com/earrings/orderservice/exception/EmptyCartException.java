package com.earrings.orderservice.exception;

/** Checkout attempted with nothing in the cart -> HTTP 400. */
public class EmptyCartException extends RuntimeException {

    public EmptyCartException(String message) {
        super(message);
    }
}
