package com.earrings.productservice.exception;

/**
 * A category name that is already taken -> HTTP 409.
 * The UNIQUE index on category.cname is the authoritative guarantee;
 * this exception just makes the message friendly.
 */
public class DuplicateResourceException extends RuntimeException {

    public DuplicateResourceException(String message) {
        super(message);
    }
}
