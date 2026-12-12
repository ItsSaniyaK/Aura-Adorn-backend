package com.earrings.productservice.security;

import com.earrings.productservice.repository.AuthSessionRepository;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Runs on every request and rebuilds the SecurityContext from the JWT.
 *
 * The token is accepted from either of two places:
 *
 *   Authorization: Bearer &lt;jwt&gt;   a script, a CLI, Postman, a server
 *   cookies[app.jwt.cookie-name]       the React app (HttpOnly, so JS cannot
 *                                      read it and an XSS bug cannot steal it)
 *
 * Which one was used matters downstream: a token in a header is not sent
 * automatically by the browser, so it cannot be abused cross-site and needs
 * no CSRF token. A token in a cookie IS sent automatically, so those
 * requests must carry a CSRF token. The filter records the source in a
 * request attribute that SecurityConfig reads to decide whether to enforce
 * CSRF, which is the same rule OWASP applies.
 *
 * Three gates, all of which must pass:
 *   1. a token is present in the header or the cookie;
 *   2. the token's signature, issuer and expiry verify;
 *   3. (optional, on by default) a matching, unexpired row still exists in
 *      the `auth` table -- so a logged-out token is dead even if the cookie
 *      somehow survived.
 *
 * The filter never rejects a request by itself. It only populates the
 * SecurityContext; authorization is then decided by the URL rules in
 * SecurityConfig, which produce a clean 401/403 through the entry point
 * rather than a raw filter error.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    /**
     * Request attribute holding where the token came from, so the CSRF
     * rules can tell an automatic cookie from a deliberate header.
     */
    public static final String CREDENTIAL_SOURCE_ATTRIBUTE = "earrings.jwt.source";

    public static final String SOURCE_HEADER = "header";
    public static final String SOURCE_COOKIE = "cookie";

    private final JwtService jwtService;
    private final AuthSessionRepository authSessionRepository;

    @Value("${app.jwt.cookie-name}")
    private String cookieName;

    @Value("${app.jwt.validate-session:true}")
    private boolean validateSession;

    public JwtAuthenticationFilter(JwtService jwtService, AuthSessionRepository authSessionRepository) {
        this.jwtService = jwtService;
        this.authSessionRepository = authSessionRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String token = readTokenFromAuthorizationHeader(request);
        String source = SOURCE_HEADER;

        if (token == null) {
            token = readTokenFromCookie(request);
            source = token == null ? null : SOURCE_COOKIE;
        }

        if (token != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            Claims claims = jwtService.parseToken(token);

            if (claims == null) {
                log.debug("Invalid or expired JWT presented on {}", request.getRequestURI());
            } else if (validateSession
                    && !authSessionRepository.isSessionActive(token, LocalDateTime.now())) {
                log.debug("JWT is signed correctly but the session was revoked: {}", request.getRequestURI());
            } else {
                AuthenticatedUser principal = toPrincipal(claims);
                List<SimpleGrantedAuthority> authorities =
                        List.of(new SimpleGrantedAuthority("ROLE_" + principal.role().toUpperCase()));

                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(principal, null, authorities);
                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                SecurityContextHolder.getContext().setAuthentication(authentication);
                request.setAttribute(CREDENTIAL_SOURCE_ATTRIBUTE, source);
            }
        }

        filterChain.doFilter(request, response);
    }

    private AuthenticatedUser toPrincipal(Claims claims) {
        return new AuthenticatedUser(
                Long.valueOf(claims.getSubject()),
                claims.get("username", String.class),
                claims.get("email", String.class),
                claims.get("role", String.class)
        );
    }

    /**
     * Prefers the header over the cookie. A server-to-server call has no
     * cookie, and if both are present the header is the more explicit
     * statement of intent.
     */
    private String readTokenFromAuthorizationHeader(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header == null || !header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return null;
        }
        String value = header.substring(7).trim();
        return value.isEmpty() ? null : value;
    }

    private String readTokenFromCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (cookieName.equals(cookie.getName())) {
                String value = cookie.getValue();
                return (value == null || value.isBlank()) ? null : value;
            }
        }
        return null;
    }
}
