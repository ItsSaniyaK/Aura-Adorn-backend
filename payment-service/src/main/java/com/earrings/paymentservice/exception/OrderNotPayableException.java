package com.earrings.paymentservice.exception;

/**
 * The order cannot be paid: already settled, or the amount is invalid
 * -> HTTP 400.
 */
public class OrderNotPayableException extends RuntimeException {

    public OrderNotPayableException(String message) {
        super(message);
    }
}
