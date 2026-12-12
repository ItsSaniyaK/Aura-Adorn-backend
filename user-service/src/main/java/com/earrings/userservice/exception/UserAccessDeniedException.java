package com.earrings.userservice.exception;

/**
 * Thrown when a signed-in caller asks for a profile that is not theirs.
 *
 * Mapped to 403 by GlobalExceptionHandler. 403 rather than 404 is a
 * deliberate choice: the account exists and the caller is not an admin, so
 * pretending otherwise would be a lie that makes real support questions
 * harder to answer.
 */
public class UserAccessDeniedException extends RuntimeException {

    public UserAccessDeniedException(String message) {
        super(message);
    }
}
