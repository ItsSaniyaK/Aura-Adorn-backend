package com.earrings.cartservice.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Shared secret used for service-to-service calls.
 *
 * order-service calls DELETE /api/cart/clear/{userid} once a payment has
 * been verified. It holds no customer JWT at that point -- it is acting on
 * the customer's behalf as a trusted internal component -- so it
 * authenticates with X-Internal-Token instead.
 *
 * The comparison is constant time so the value cannot be recovered by
 * measuring response latency. When INTERNAL_SERVICE_TOKEN is not
 * configured, every check fails, which keeps an unconfigured deployment
 * closed rather than open.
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
}
