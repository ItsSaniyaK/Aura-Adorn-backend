package com.earrings.productservice.exception;

/** Too many images, or a URL that is not a safe http(s) link -> HTTP 400. */
public class InvalidImageUrlException extends RuntimeException {

    public InvalidImageUrlException(String message) {
        super(message);
    }
}
