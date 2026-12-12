package com.earrings.paymentservice.exception;

/** The payment belongs to another account -> HTTP 403. */
public class PaymentAccessDeniedException extends RuntimeException {

    public PaymentAccessDeniedException(String message) {
        super(message);
    }
}
