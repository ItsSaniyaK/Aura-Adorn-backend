package com.earrings.authservice.controller;

import com.earrings.authservice.dto.ApiResponse;
import com.earrings.authservice.dto.LoginRequest;
import com.earrings.authservice.dto.LoginResponse;
import com.earrings.authservice.dto.SessionResponse;
import com.earrings.authservice.security.AuthenticatedUser;
import com.earrings.authservice.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * auth-service HTTP API.
 *
 *  POST /api/auth/login     public   -> sets the HTTP-only JWT cookie
 *  GET  /api/auth/session   public   -> "am I logged in?" + issues the CSRF cookie
 *  GET  /api/auth/me        auth     -> current profile from the JWT
 *  POST /api/auth/logout    auth     -> revokes the session, clears the cookie
 *
 * The frontend never sees the token itself; it only ever learns whether a
 * session exists. That is why there is no /api/auth/token endpoint.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<LoginResponse>> login(@Valid @RequestBody LoginRequest request,
                                                            HttpServletResponse response) {
        LoginResponse result = authService.login(request, response);
        return ResponseEntity.ok(ApiResponse.ok(result.getMessage(), result));
    }

    /**
     * Called by the SPA on every page load.
     *
     * Anonymous visitors get 200 with authenticated=false rather than 401,
     * because "not logged in yet" is a normal state, not an error.
     * The call also triggers the XSRF-TOKEN cookie that login needs.
     */
    @GetMapping("/session")
    public ResponseEntity<ApiResponse<SessionResponse>> session(
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        if (currentUser == null) {
            return ResponseEntity.ok(ApiResponse.ok("Not signed in.", SessionResponse.anonymous()));
        }
        SessionResponse session = new SessionResponse(
                true, currentUser.userid(), currentUser.username(), currentUser.email(),
                currentUser.role(), "Signed in.");
        return ResponseEntity.ok(ApiResponse.ok("Signed in.", session));
    }

    /** The CSRF token itself is also returned here for clients that prefer
     *  the body over reading the cookie. */
    @GetMapping("/csrf")
    public ResponseEntity<ApiResponse<String>> csrf(org.springframework.security.web.csrf.CsrfToken csrfToken) {
        return ResponseEntity.ok(ApiResponse.ok("CSRF token ready.", csrfToken.getToken()));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<SessionResponse>> me(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        SessionResponse session = new SessionResponse(
                true, currentUser.userid(), currentUser.username(), currentUser.email(),
                currentUser.role(), "Signed in.");
        return ResponseEntity.ok(ApiResponse.ok("Profile fetched.", session));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(@AuthenticationPrincipal AuthenticatedUser currentUser,
                                                    HttpServletRequest request,
                                                    HttpServletResponse response) {
        authService.logout(currentUser, request, response);
        return ResponseEntity.ok(ApiResponse.ok("Signed out successfully."));
    }
}
