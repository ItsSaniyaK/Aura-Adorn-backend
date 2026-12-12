package com.earrings.cartservice.exception;

/** Unknown cart line, or a product/category id that does not exist -> 404. */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
