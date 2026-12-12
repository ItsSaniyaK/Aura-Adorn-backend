package com.earrings.userservice.exception;

/** Thrown when an entity referenced by id does not exist -> HTTP 404. */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
