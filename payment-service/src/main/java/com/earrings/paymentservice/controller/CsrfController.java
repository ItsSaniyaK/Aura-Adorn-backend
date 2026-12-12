package com.earrings.paymentservice.controller;

import com.earrings.paymentservice.dto.ApiResponse;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Hands the CSRF token to the client in the response BODY.
 *
 * WHY THIS EXISTS
 * ----------------
 * The normal double-submit flow is: the server sets a readable
 * `XSRF-TOKEN` cookie, the browser's JavaScript copies it into the
 * `X-XSRF-TOKEN` header, and the server compares the two.
 *
 * That works while the app and the API are on the same host -- cookies do
 * not care about ports, so `localhost:5173` can read a cookie set by
 * `localhost:8082`.
 *
 * In production the app is on `*.vercel.app` and the services are on
 * `*.onrender.com`. A cookie set by auth-service is host-only, so the
 * frontend's JavaScript cannot read it: document.cookie on the Vercel
 * origin does not include a cookie belonging to the Render origin. The
 * browser still SENDS the cookie, but nothing can read the value to copy
 * into the header -- and every write would fail with 403.
 *
 * Returning the token in the body closes that gap. The client asks for it
 * explicitly, once per service, and replays it on subsequent writes. The
 * token is not a secret (an attacker on another origin still cannot read
 * this response), so this is safe: it is exactly the value the cookie
 * already carries, delivered by a route the client controls.
 *
 * The cookie is still what the server validates against, so the two must
 * match -- and they do, because Spring generates the token once and both
 * the cookie and this body carry the same string.
 */
@RestController
public class CsrfController {

    /**
     * GET /api/csrf -> the current token.
     *
     * Safe to call at any time. Calling it is also what CREATES the token
     * if the client has none yet, so the very first call returns a value
     * that is simultaneously written to the cookie.
     */
    @GetMapping("/api/csrf")
    public org.springframework.http.ResponseEntity<ApiResponse<String>> csrf(CsrfToken csrfToken) {
        return org.springframework.http.ResponseEntity.ok(
                ApiResponse.ok("CSRF token ready.", csrfToken.getToken()));
    }
}
