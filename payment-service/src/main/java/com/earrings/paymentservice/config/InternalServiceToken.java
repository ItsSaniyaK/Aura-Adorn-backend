package com.earrings.paymentservice.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Shared secret for service-to-service calls.
 *
 * payment-service presents this on PUT /api/orders/{id}/status, which is
 * how it proves to order-service that a status change really came from a
 * verified Razorpay callback and not from a customer's browser.
 *
 * With no token configured every check fails, so a misconfigured
 * deployment cannot settle orders.
 */
@Component
public class InternalServiceToken {

    @Value("${app.internal.service-token:}")
    private String expectedToken;

    public boolean isValid(String provided) {
        if (expectedToken == null || expectedToken.isBlank() || provided == null || provided.isBlank()) {
            return false;
        }
        return MessageDigest.isEqual(
                expectedToken.getBytes(StandardCharsets.UTF_8),
                provided.getBytes(StandardCharsets.UTF_8)
        );
    }

    /** The configured value, for attaching to our own outbound calls. */
    public String currentToken() {
        return (expectedToken == null || expectedToken.isBlank()) ? null : expectedToken;
    }
}
