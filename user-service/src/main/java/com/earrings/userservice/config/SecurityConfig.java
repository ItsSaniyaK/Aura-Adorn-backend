package com.earrings.userservice.config;

import com.earrings.userservice.security.CsrfCookieFilter;
import com.earrings.userservice.security.JwtAuthenticationFilter;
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

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

/**
 * Spring Security for user-service.
 *
 * WHAT IS PUBLIC
 *   POST /api/users/register     -- you cannot require a session to create
 *                                   the account that the session will be
 *                                   for. It creates CUSTOMERs only, and
 *                                   a role can never be supplied in the
 *                                   body (see RegisterRequest).
 *   GET  /api/csrf               -- issues the double-submit token.
 *
 * WHAT IS NOT
 *   GET /api/users/{id}          a profile holds an email address, a mobile
 *   PUT /api/users/{id}          number and a street address. Anonymous
 *                                access would turn a guessable id into a
 *                                customer list, so a valid JWT is required
 *                                and the controller additionally checks
 *                                that the caller is the owner.
 *
 * The one route that is NOT session-based is the internal role change
 * (PUT /api/users/{id}/role), authorised by the shared X-Internal-Token
 * instead -- a browser must never be able to promote itself to ADMIN, and
 * the promotion is a one-off administrative action that has no user
 * session to ride on.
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
        // Do not resolve the token as a request attribute on every call: the
        // value travels in the X-XSRF-TOKEN header, and forcing resolution
        // here would write a new token on every request.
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
                    .requestMatchers("/api/csrf").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/users/register").permitAll()

                    // The internal role change. Deliberately NOT permitAll():
                    // the route is open only to a caller holding the shared
                    // secret, and the controller re-checks the token so the
                    // rule and the code cannot drift apart.
                    .requestMatchers(HttpMethod.PUT, "/api/users/*/role")
                    .access((authentication, context) -> new AuthorizationDecision(
                            internalServiceToken.isValid(
                                    context.getRequest().getHeader("X-Internal-Token"))))

                    .anyRequest().authenticated())
            .exceptionHandling(ex -> ex
                    .authenticationEntryPoint((request, response, authException) ->
                            writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                                    "Please sign in to view this profile."))
                    .accessDeniedHandler((request, response, deniedException) ->
                            writeError(response, HttpServletResponse.SC_FORBIDDEN,
                                    "You can only change your own profile.")))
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
        // Wildcards cannot be combined with credentials, so real origins
        // must be listed in CORS_ALLOWED_ORIGINS.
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
     * Answers 401/403 in the same envelope as every other service, so the
     * frontend's error handling does not need a special case for this one.
     */
    private void writeError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        String errorName = status == HttpServletResponse.SC_UNAUTHORIZED ? "Unauthorized" : "Forbidden";
        response.getWriter().write(
                "{\"success\":false,\"message\":\"" + message + "\",\"data\":null,\"error\":\"" + errorName + "\"}");
    }

    /**
     * A request that presents a token in the Authorization header cannot be
     * forged by a third-party site, because the browser does not attach
     * that header on its own. Such requests are exempt from CSRF.
     */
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
     * The CsrfFilter runs before the authorization rules, so the internal
     * role change needs this as well as its own rule: without it the call is
     * rejected with a 403 before the token is ever looked at.
     *
     * The token is VALIDATED, not merely present. A cross-site attacker can
     * make a victim's browser issue a request, but not one carrying a custom
     * header the server requires, because that forces a CORS preflight which
     * only passes for an allowed origin.
     */
    record InternalTokenRequestMatcher(InternalServiceToken internalServiceToken)
            implements org.springframework.security.web.util.matcher.RequestMatcher {
        @Override
        public boolean matches(HttpServletRequest request) {
            return internalServiceToken.isValid(request.getHeader("X-Internal-Token"));
        }
    }
}
