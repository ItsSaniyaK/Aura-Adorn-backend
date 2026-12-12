package com.earrings.paymentservice.exception;

/**
 * Razorpay could not be reached, or the credentials are not configured
 * -> HTTP 502.
 *
 * The customer never sees the underlying reason: a Razorpay error body can
 * contain account detail. The real cause goes to the log.
 */
public class PaymentGatewayException extends RuntimeException {

    public PaymentGatewayException(String message) {
        super(message);
    }
}
