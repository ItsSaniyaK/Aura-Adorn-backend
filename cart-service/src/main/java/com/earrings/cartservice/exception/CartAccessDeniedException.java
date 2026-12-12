package com.earrings.cartservice.exception;

/**
 * A cart line belongs to somebody else -> HTTP 403.
 *
 * Thrown instead of a 404 on purpose: answering "not found" would hide
 * the real problem, and the owner check has already been logged.
 */
public class CartAccessDeniedException extends RuntimeException {

    public CartAccessDeniedException(String message) {
        super(message);
    }
}
