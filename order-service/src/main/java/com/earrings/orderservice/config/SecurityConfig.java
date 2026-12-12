package com.earrings.orderservice.config;

import com.earrings.orderservice.security.AuthenticatedUser;
import com.earrings.orderservice.security.CsrfCookieFilter;
import com.earrings.orderservice.security.JwtAuthenticationFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

import java.util.Arrays;
import java.util.List;

/**
 * Spring Security for order-service.
 *
 * Every order route requires a signed-in customer or a trusted internal
 * service. There is no public order book: an order always belongs to
 * someone.
 *
 * The one route with an unusual rule is PUT /api/orders/{id}/status. It
 * accepts EITHER a signed-in ADMIN (the admin console reconciling an order
 * whose payment callback was lost) OR a valid X-Internal-Token
 * (payment-service, which has no user session, settling a verified
 * payment). That is an explicit OR rather than permitAll(), because
 * permitAll() here would let any customer mark their own order paid.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {
    private static CookieCsrfTokenRepository csrfTokenRepository() {
        CookieCsrfTokenRepository repository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        // Cross-site deployment (Vercel -> Render): without SameSite=None the
        // browser withholds the XSRF-TOKEN cookie on POSTs and every write 403s.
        repository.setCookieCustomizer(cookie -> cookie.path("/").sameSite("None").secure(true));
        return repository;
    }


    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final InternalServiceToken internalServiceToken;

    @Value("${app.cors.allowed-origins}")
    private String allowedOrigins;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter,
                          InternalServiceToken internalServiceToken) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.internalServiceToken = internalServiceToken;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {

        CsrfTokenRequestAttributeHandler csrfRequestHandler = new CsrfTokenRequestAttributeHandler();
        csrfRequestHandler.setCsrfRequestAttributeName(null);

        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(csrf -> csrf
                    .csrfTokenRepository(csrfTokenRepository())
                    .csrfTokenRequestHandler(csrfRequestHandler)
                    .ignoringRequestMatchers(
                            new BearerHeaderMatcher(),
                            new InternalTokenRequestMatcher(internalServiceToken)))
            .sessionManagement(session -> session
                    .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .formLogin(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)
            .logout(AbstractHttpConfigurer::disable)
            .headers(headers -> headers
                    .frameOptions(frame -> frame.deny())
                    .httpStrictTransportSecurity(hsts -> hsts
                            .includeSubDomains(true)
                            .maxAgeInSeconds(31536000)))
            .authorizeHttpRequests(auth -> auth
                    .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                    .requestMatchers("/error").permitAll()
                    // Hands out the double-submit token. Must be reachable
                    // before the customer has a session, or the first write
                    // after login would have nothing to send.
                    .requestMatchers("/api/csrf").permitAll()

                    // payment-service -> order-service after a verified
                    // payment, and the admin console's reconciliation buttons.
                    //
                    // EITHER a valid X-Internal-Token OR a signed-in ADMIN.
                    // It has to be both: the token is how payment-service --
                    // which has no user session -- settles an order, and the
                    // admin is how a human reconciles one the webhook missed.
                    // Neither path alone is enough, which is why this is an
                    // OR rather than permitAll(): a permitAll here would let
                    // any customer mark their own order paid.
                    .requestMatchers(HttpMethod.PUT, "/api/orders/*/status")
                    .access((authentication, context) -> {
                        boolean trustedService = internalServiceToken.isValid(
                                context.getRequest().getHeader("X-Internal-Token"));
                        return new AuthorizationDecision(trustedService || isAdmin(authentication.get()));
                    })

                    // Everything else belongs to a signed-in customer; the
                    // controller additionally checks that they only touch
                    // their own orders.
                    .anyRequest().authenticated())
            .exceptionHandling(ex -> ex
                    .authenticationEntryPoint((request, response, authException) ->
                            writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                                    "Please sign in to continue."))
                    .accessDeniedHandler((request, response, deniedException) ->
                            writeError(response, HttpServletResponse.SC_FORBIDDEN,
                                    "You do not have permission to perform this action.")))
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
            .addFilterAfter(new CsrfCookieFilter(),
                    org.springframework.security.web.csrf.CsrfFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        List<String> origins = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toList();
        config.setAllowedOrigins(origins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Content-Type", "X-XSRF-TOKEN", "Authorization", "X-Internal-Token"));
        config.setExposedHeaders(List.of("Set-Cookie"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public CorsFilter corsFilter() {
        return new CorsFilter(corsConfigurationSource());
    }

    /**
     * True when the caller is a signed-in administrator.
     *
     * The check is on the principal the JWT filter produced, never on
     * anything the request body claims, and {@code isAuthenticated()} is
     * tested first because Spring represents an anonymous caller as an
     * {@code AnonymousAuthenticationToken} that technically reports itself
     * as authenticated.
     */
    private boolean isAdmin(org.springframework.security.core.Authentication authentication) {
        return authentication != null
                && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof AuthenticatedUser user
                && user.isAdmin();
    }

    private void writeError(HttpServletResponse response, int status, String message) throws java.io.IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        String errorName = status == HttpServletResponse.SC_UNAUTHORIZED ? "Unauthorized" : "Forbidden";
        response.getWriter().write(
                "{\"success\":false,\"message\":\"" + message + "\",\"data\":null,\"error\":\"" + errorName + "\"}");
    }

    static class BearerHeaderMatcher
            implements org.springframework.security.web.util.matcher.RequestMatcher {
        @Override
        public boolean matches(HttpServletRequest request) {
            String header = request.getHeader("Authorization");
            return header != null && header.regionMatches(true, 0, "Bearer ", 0, 7);
        }
    }

    /**
     * Exempts a request that presents a VALID {@code X-Internal-Token}.
     *
     * This is what lets payment-service mark an order SUCCESS. The CsrfFilter
     * runs before the authorization rules, so without this exemption the
     * internal PUT is rejected with a 403 first: the customer is charged and
     * the payment is saved, but the order stays CREATED and the cart is
     * never cleared.
     *
     * The token is VALIDATED, not merely present. A cross-site attacker can
     * make a victim's browser issue a request, but not one carrying a custom
     * header the server requires, because that forces a CORS preflight which
     * only passes for an allowed origin. So the real secret is itself proof
     * the request was not a drive-by.
     */
    record InternalTokenRequestMatcher(InternalServiceToken internalServiceToken)
            implements org.springframework.security.web.util.matcher.RequestMatcher {
        @Override
        public boolean matches(HttpServletRequest request) {
            return internalServiceToken.isValid(request.getHeader("X-Internal-Token"));
        }
    }
}
