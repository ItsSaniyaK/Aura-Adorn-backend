package com.earrings.orderservice.entity;

import java.util.Locale;

/**
 * The three states an order can be in.
 *
 *   CREATED  the order exists, payment has not been confirmed yet
 *   SUCCESS  Razorpay payment was verified by payment-service
 *   FAILED   payment failed or was rejected during verification
 *
 * The database has a matching CHECK constraint; this enum is the Java
 * side of the same rule.
 */
public enum OrderStatus {

    CREATED,
    SUCCESS,
    FAILED;

    /** Accepts "success", "SUCCESS" etc. Returns null when unrecognised. */
    public static OrderStatus from(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return OrderStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    /** Whether moving from this state to {@code next} makes sense. */
    public boolean canTransitionTo(OrderStatus next) {
        return switch (this) {
            case CREATED -> next == SUCCESS || next == FAILED;
            // A settled order is final. Re-opening it would allow a replayed
            // payment callback to change history.
            case SUCCESS, FAILED -> false;
        };
    }
}
