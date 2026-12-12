package com.earrings.userservice.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;

/**
 * Guards the few endpoints that must not be callable by the public
 * browser client, such as promoting a user to ADMIN.
 *
 * Instead of exposing a second JWT implementation inside user-service, the
 * caller has to present the shared INTERNAL_SERVICE_TOKEN in the
 * X-Internal-Token header. The value is compared in constant time so it
 * cannot be guessed by timing the response.
 *
 * This is the same mechanism the other services use for service-to-service
 * calls (payment-service -> order-service).
 */
@Component
public class InternalServiceToken {

    @Value("${app.internal.service-token:}")
    private String expectedToken;

    /**
     * @return true when the supplied header matches the configured token.
     *         Always false when no token is configured, so a deployment that
     *         forgot to set the variable is closed rather than open.
     */
    public boolean isValid(String provided) {
        if (expectedToken == null || expectedToken.isBlank() || provided == null) {
            return false;
        }
        return MessageDigest.isEqual(
                expectedToken.getBytes(StandardCharsets.UTF_8),
                provided.getBytes(StandardCharsets.UTF_8)
        );
    }

    /** Convenience for callers that pass a raw header array. */
    public boolean isValid(String[] headerValues) {
        return headerValues != null
                && headerValues.length > 0
                && Arrays.stream(headerValues).anyMatch(this::isValid);
    }
}
