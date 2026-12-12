package com.earrings.authservice.service.impl;

import com.earrings.authservice.dto.LoginRequest;
import com.earrings.authservice.dto.LoginResponse;
import com.earrings.authservice.entity.Auth;
import com.earrings.authservice.entity.UserCredential;
import com.earrings.authservice.exception.InvalidCredentialsException;
import com.earrings.authservice.repository.AuthRepository;
import com.earrings.authservice.repository.UserCredentialRepository;
import com.earrings.authservice.security.AuthenticatedUser;
import com.earrings.authservice.security.JwtService;
import com.earrings.authservice.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Service
public class AuthServiceImpl implements AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);

    private final UserCredentialRepository userCredentialRepository;
    private final AuthRepository authRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Value("${app.jwt.cookie-name}")
    private String cookieName;

    @Value("${app.jwt.cookie-secure:false}")
    private boolean cookieSecure;

    @Value("${app.jwt.cookie-same-site:Lax}")
    private String cookieSameSite;

    @Value("${app.jwt.cookie-path:/}")
    private String cookiePath;

    @Value("${app.jwt.cookie-domain:}")
    private String cookieDomain;

    public AuthServiceImpl(UserCredentialRepository userCredentialRepository,
                           AuthRepository authRepository,
                           PasswordEncoder passwordEncoder,
                           JwtService jwtService) {
        this.userCredentialRepository = userCredentialRepository;
        this.authRepository = authRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Override
    @Transactional
    public LoginResponse login(LoginRequest request, HttpServletResponse response) {
        String identifier = request.getIdentifier().trim();

        // Try email first, then username.
        Optional<UserCredential> found = userCredentialRepository.findByEmailIgnoreCase(identifier);
        if (found.isEmpty()) {
            found = userCredentialRepository.findByUsernameIgnoreCase(identifier);
        }

        if (found.isEmpty()) {
            // Do a throwaway comparison so a missing account and a wrong
            // password take a similar amount of time -- this avoids turning
            // the endpoint into an email-enumeration oracle.
            passwordEncoder.matches(request.getPassword(), DUMMY_HASH);
            throw new InvalidCredentialsException("Invalid email or password.");
        }

        UserCredential user = found.get();
        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new InvalidCredentialsException("Invalid email or password.");
        }

        // 1. mint the token
        String token = jwtService.generateToken(
                user.getUserid(), user.getUsername(), user.getEmail(), user.getRole());

        // 2. remember the session so it can be revoked on logout
        Auth auth = new Auth();
        auth.setUserid(user.getUserid());
        auth.setToken(token);
        auth.setCreatedAt(LocalDateTime.now());
        auth.setExpiredAt(jwtService.resolveExpiry(jwtService.parseToken(token)));
        authRepository.save(auth);

        // 3. hand it to the browser as an HTTP-only cookie
        writeAuthCookie(response, token, jwtService.getExpirationSeconds());

        log.info("User {} signed in", user.getEmail());
        return new LoginResponse(
                user.getUserid(), user.getUsername(), user.getEmail(), user.getRole(),
                "Signed in successfully.", jwtService.getExpirationSeconds());
    }

    @Override
    @Transactional
    public void logout(AuthenticatedUser currentUser, HttpServletRequest request, HttpServletResponse response) {
        // Revoke server-side: any copy of this token stops working at once.
        long removed = authRepository.deleteByUserid(currentUser.userid());
        log.info("User {} signed out ({} session(s) revoked)", currentUser.email(), removed);

        clearAuthCookie(response);
    }

    @Override
    @Transactional
    public int purgeExpiredSessions() {
        int removed = (int) authRepository.deleteByExpiredAtBefore(LocalDateTime.now());
        if (removed > 0) {
            log.info("Purged {} expired session row(s)", removed);
        }
        return removed;
    }

    // ------------------------------------------------------------------
    //  cookie plumbing
    // ------------------------------------------------------------------

    /**
     * Builds the Set-Cookie header.
     *
     * HttpOnly  - JavaScript can never read the JWT, so an XSS bug cannot
     *             exfiltrate the session.
     * Secure    - only sent over HTTPS (true in production).
     * SameSite  - None in production so the cookie survives the
     *             vercel.app -> onrender.com cross-site hop; browsers only
     *             accept SameSite=None together with Secure. Lax locally.
     */
    private void writeAuthCookie(HttpServletResponse response, String token, long maxAgeSeconds) {
        ResponseCookie.ResponseCookieBuilder builder = ResponseCookie.from(cookieName, token)
                .httpOnly(true)
                .secure(cookieSecure)
                .path(cookiePath)
                .maxAge(maxAgeSeconds);

        builder.sameSite(resolveSameSite(cookieSameSite));

        if (cookieDomain != null && !cookieDomain.isBlank()) {
            builder.domain(cookieDomain);
        }

        // SameSite=None is the only value that lets the cookie travel from
        // the Vercel origin to the Render origin; browsers reject
        // SameSite=None on an insecure (http) connection, so local dev
        // stays on Lax.
        if (!cookieSecure && "None".equalsIgnoreCase(cookieSameSite)) {
            log.warn("COOKIE_SAME_SITE=None requires COOKIE_SECURE=true. "
                    + "Falling back to Lax for local development.");
            builder.sameSite("Lax");
        }

        response.addHeader(HttpHeaders.SET_COOKIE, builder.build().toString());
    }

    private void clearAuthCookie(HttpServletResponse response) {
        ResponseCookie.ResponseCookieBuilder builder = ResponseCookie.from(cookieName, "")
                .httpOnly(true)
                .secure(cookieSecure)
                .path(cookiePath)
                .maxAge(0);   // instruct the browser to delete it now

        builder.sameSite("None".equalsIgnoreCase(cookieSameSite) && cookieSecure
                ? "None"
                : "Lax");

        if (cookieDomain != null && !cookieDomain.isBlank()) {
            builder.domain(cookieDomain);
        }
        response.addHeader(HttpHeaders.SET_COOKIE, builder.build().toString());
    }

    /** Only the literal values below are accepted by ResponseCookie. */
    private String resolveSameSite(String raw) {
        String value = (raw == null ? "Lax" : raw.trim());
        return switch (value.toLowerCase()) {
            case "none", "strict", "lax" -> value;
            default -> "Lax";
        };
    }

    /**
     * A valid BCrypt hash of a value nobody can guess. Comparing against it
     * costs the same as a real check, keeping the timing of "unknown user"
     * and "wrong password" indistinguishable.
     */
    private static final String DUMMY_HASH =
            "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";
}
