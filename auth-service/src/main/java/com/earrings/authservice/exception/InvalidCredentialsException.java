package com.earrings.authservice.exception;

/**
 * Wrong email/username, or wrong password -> HTTP 401.
 *
 * One exception for both cases on purpose: distinguishing them would let
 * anyone check whether an address has an account here.
 */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException(String message) {
        super(message);
    }
}
