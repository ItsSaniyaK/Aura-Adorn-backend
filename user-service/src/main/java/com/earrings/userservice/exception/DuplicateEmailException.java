package com.earrings.userservice.exception;

/** Thrown when a unique column (email) would be violated -> HTTP 409. */
public class DuplicateEmailException extends RuntimeException {

    public DuplicateEmailException(String message) {
        super(message);
    }
}
