package com.earrings.orderservice.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Shared secret for service-to-service calls.
 *
 * payment-service calls PUT /api/orders/{id}/status once Razorpay has
 * confirmed a payment. It has no customer JWT at that moment, so it proves
 * itself with X-Internal-Token instead.
 *
 * The comparison is constant time. With no INTERNAL_SERVICE_TOKEN set,
 * every check fails, so a half-configured deployment is closed rather than
 * open.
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
