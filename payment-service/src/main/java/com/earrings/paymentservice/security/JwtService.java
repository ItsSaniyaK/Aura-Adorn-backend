package com.earrings.paymentservice.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.io.DecodingException;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;

/**
 * Creates and verifies the platform JWT (HS256).
 *
 * Token layout
 * ------------
 *   sub      = userid      (numeric, so services can trust it directly)
 *   email    = login email
 *   username = display name
 *   role     = CUSTOMER | ADMIN
 *   iss      = earings-auth-service
 *   iat/exp  = issued at / expiry
 *
 * The same {@code app.jwt.secret} value is configured in every service,
 * so a token minted at login verifies in cart-service, order-service,
 * payment-service and product-service without any extra call to
 * auth-service.
 */
@Service
public class JwtService {

    private static final Logger log = LoggerFactory.getLogger(JwtService.class);

    @Value("${app.jwt.secret}")
    private String secret;

    @Value("${app.jwt.issuer:earrings-auth-service}")
    private String issuer;

    @Value("${app.jwt.expiration-minutes:1440}")
    private long expirationMinutes;

    private SecretKey signingKey;

    @PostConstruct
    void initialiseKey() {
        byte[] keyBytes = resolveKeyBytes(secret);
        if (keyBytes.length < 32) {
            // HS256 needs at least 256 bits. Failing loudly at startup is far
            // better than shipping a weak signing key.
            throw new IllegalStateException(
                    "JWT_SECRET is too weak. It must be at least 32 characters "
                    + "(generate one with: openssl rand -base64 48).");
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        log.info("JWT signing key initialised ({} bits), token lifetime {} minute(s)",
                keyBytes.length * 8, expirationMinutes);
    }

    /**
     * Accepts either a Base64 encoded key (what {@code openssl rand -base64 48}
     * and most hosting UIs hand you) or a plain passphrase.
     *
     * The exception to catch is {@link DecodingException}, not
     * {@link IllegalArgumentException}. JJWT's hierarchy is
     *
     *   DecodingException -> CodecException -> io.IOException -> JwtException
     *                                                        -> RuntimeException
     *
     * so a malformed Base64 string is a {@code RuntimeException} but is NOT
     * an {@code IllegalArgumentException}. Catching the wrong one lets the
     * exception escape {@code initialiseKey()}, the {@code @PostConstruct}
     * fails, and the service refuses to start -- so a perfectly reasonable
     * passphrase like "dev-only-insecure-jwt-secret-..." bricks the whole
     * application rather than being accepted.
     */
    private byte[] resolveKeyBytes(String value) {
        try {
            return Decoders.BASE64.decode(value);
        } catch (DecodingException notBase64) {
            return value.getBytes(StandardCharsets.UTF_8);
        }
    }

    /**
     * Mints a signed token for the given user.
     *
     * @return the compact JWS string that will be stored in the auth table
     *         and written to the HTTP-only cookie.
     */
    public String generateToken(Long userid, String username, String email, String role) {
        Instant now = Instant.now();
        Instant expiry = now.plusSeconds(expirationMinutes * 60);

        return Jwts.builder()
                .issuer(issuer)
                .subject(String.valueOf(userid))
                .claim("username", username)
                .claim("email", email)
                .claim("role", role)
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }

    /**
     * Verifies the signature, issuer and expiry.
     *
     * @return the claims, or {@code null} when the token is absent,
     *         tampered with, or expired. Returning null instead of throwing
     *         keeps the authentication filter simple.
     */
    public Claims parseToken(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        try {
            return Jwts.parser()
                    .verifyWith(signingKey)
                    .requireIssuer(issuer)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (JwtException | IllegalArgumentException ex) {
            log.debug("Rejected JWT: {}", ex.getMessage());
            return null;
        }
    }

    /** Absolute expiry of the token currently being processed. */
    public LocalDateTime resolveExpiry(Claims claims) {
        if (claims == null || claims.getExpiration() == null) {
            return LocalDateTime.now().plusMinutes(expirationMinutes);
        }
        return LocalDateTime.ofInstant(claims.getExpiration().toInstant(), ZoneId.systemDefault());
    }

    public long getExpirationSeconds() {
        return expirationMinutes * 60;
    }
}
