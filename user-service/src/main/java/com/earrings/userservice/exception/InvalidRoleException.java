package com.earrings.userservice.exception;

/** Thrown when a caller supplies a role name outside the enum -> HTTP 400. */
public class InvalidRoleException extends RuntimeException {

    public InvalidRoleException(String message) {
        super(message);
    }
}
