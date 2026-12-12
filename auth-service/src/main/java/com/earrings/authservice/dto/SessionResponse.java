package com.earrings.authservice.dto;

/**
 * Returned by GET /api/auth/session.
 *
 * The React app calls this once on boot. It answers two questions at the
 * same time:
 *   - "am I still logged in after a page refresh?"  (cookie is still valid)
 *   - "what is my CSRF token?"                       (XSRF-TOKEN cookie set)
 * so the app never has to guess from localStorage.
 */
public class SessionResponse {

    private boolean authenticated;
    private Long userid;
    private String username;
    private String email;
    private String role;
    private String message;

    public SessionResponse(boolean authenticated, Long userid, String username, String email,
                           String role, String message) {
        this.authenticated = authenticated;
        this.userid = userid;
        this.username = username;
        this.email = email;
        this.role = role;
        this.message = message;
    }

    public static SessionResponse anonymous() {
        return new SessionResponse(false, null, null, null, null, "Not signed in.");
    }

    public boolean isAuthenticated() {
        return authenticated;
    }

    /**
     * The caller's own id, taken from the JWT -- never from the request.
     * The account page uses it to address GET/PUT /api/users/{id}, which
     * is why the app needs no second copy of "who am I".
     */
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
}
