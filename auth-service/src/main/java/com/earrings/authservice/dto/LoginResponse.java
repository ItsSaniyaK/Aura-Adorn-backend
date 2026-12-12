package com.earrings.authservice.dto;

/**
 * What the SPA is told after a successful login.
 *
 * There is deliberately no token field. The JWT has already been written
 * to an HTTP-only cookie by the time this object is serialised, so
 * JavaScript cannot read it even if it tried -- which is the whole point
 * of the cookie approach (no localStorage, so no XSS token theft).
 */
public class LoginResponse {

    private Long userid;
    private String username;
    private String email;
    private String role;
    private String message;
    private long expiresInSeconds;

    public LoginResponse(Long userid, String username, String email, String role,
                         String message, long expiresInSeconds) {
        this.userid = userid;
        this.username = username;
        this.email = email;
        this.role = role;
        this.message = message;
        this.expiresInSeconds = expiresInSeconds;
    }

    public Long getUserid() {
        return userid;
    }

    public String getUsername() {
        return username;
    }

    public String getEmail() {
        return email;
    }

    public String getRole() {
        return role;
    }

    public String getMessage() {
        return message;
    }

    public long getExpiresInSeconds() {
        return expiresInSeconds;
    }
}
