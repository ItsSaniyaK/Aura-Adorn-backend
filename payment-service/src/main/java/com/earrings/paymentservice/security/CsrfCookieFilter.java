package com.earrings.paymentservice.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Makes the double-submit CSRF cookie actually appear in the browser.
 *
 * Spring Security 6 defers CSRF token creation until something reads the
 * token, so on a plain GET the XSRF-TOKEN cookie would never be written and
 * the SPA would have nothing to echo back in the X-XSRF-TOKEN header.
 * Reading {@code getToken()} here forces the write, and it must sit
 * <em>after</em> CsrfFilter in the chain for the attribute to be present.
 *
 * CookieCsrfTokenRepository is configured with httpOnly(false) on purpose:
 * the value has to be readable by JavaScript, which is safe because a CSRF
 * token is not a credential -- the attacker still cannot read it
 * cross-origin, and the real credential (the JWT) stays HTTP-only.
 */
public class CsrfCookieFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        CsrfToken csrfToken = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        if (csrfToken != null) {
            csrfToken.getToken();
        }
        filterChain.doFilter(request, response);
    }
}
