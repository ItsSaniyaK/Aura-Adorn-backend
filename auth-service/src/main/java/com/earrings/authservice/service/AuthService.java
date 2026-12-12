package com.earrings.authservice.service;

import com.earrings.authservice.dto.LoginRequest;
import com.earrings.authservice.dto.LoginResponse;
import com.earrings.authservice.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Business rules for login / logout / session inspection.
 */
public interface AuthService {

    /**
     * Verifies the credentials, creates a JWT, stores it in the `auth`
     * table and writes the HTTP-only cookie on the response.
     *
     * @throws com.earrings.authservice.exception.InvalidCredentialsException
     *         when the identifier or the password is wrong. The same
     *         exception (and message) is used for both, so the endpoint
     *         cannot be used to discover which emails are registered.
     */
    LoginResponse login(LoginRequest request, HttpServletResponse response);

    /** Deletes the session row and expires the cookie in the browser. */
    void logout(AuthenticatedUser currentUser, HttpServletRequest request, HttpServletResponse response);

    /** Removes expired rows from `auth`. Safe to call on a schedule. */
    int purgeExpiredSessions();
}
