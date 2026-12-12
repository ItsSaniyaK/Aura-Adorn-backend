package com.earrings.cartservice.config;

import com.earrings.cartservice.security.CsrfCookieFilter;
import com.earrings.cartservice.security.JwtAuthenticationFilter;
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
 * Spring Security for cart-service.
 *
 * Every cart endpoint requires a signed-in customer. There is no public
 * cart: an anonymous visitor has nothing to own one.
 *
 * The single exception is the internal clear call from order-service,
 * which is authorised by the shared X-Internal-Token instead of by a
 * user session. That rule is expressed with an explicit AuthorizationManager
 * rather than a permitAll(), because permitAll() here would let anyone
 * delete any cart on the platform.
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

                    // DELETE /api/cart/clear (customer clearing their own cart)
                    .requestMatchers(HttpMethod.DELETE, "/api/cart/clear").authenticated()

                    // order-service -> cart-service, after a verified payment (or admin/owner)
                    .requestMatchers(HttpMethod.DELETE, "/api/cart/clear/*")
                    .access((authentication, context) -> {
                        boolean internal = internalServiceToken.isValid(
                                context.getRequest().getHeader("X-Internal-Token"));
                        boolean authenticated = authentication.get() != null && authentication.get().isAuthenticated();
                        return new AuthorizationDecision(internal || authenticated);
                    })

                    .anyRequest().authenticated())
            .exceptionHandling(ex -> ex
                    .authenticationEntryPoint((request, response, authException) ->
                            writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                                    "Please sign in to use your cart."))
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
     * Without this, DELETE /api/cart/clear/{userid} from order-service is
     * rejected by the CsrfFilter with a 403 before the internal-token rule
     * is ever consulted -- the call carries no CSRF header, because
     * order-service is a server, not a browser. The customer is charged, the
     * payment is recorded, and then the cart is never emptied.
     *
     * The token is VALIDATED here rather than merely checked for presence. A
     * cross-site attacker can make a victim's browser send a request, but it
     * cannot make that request carry a custom header the server chooses to
     * require: setting one forces a CORS preflight, and the preflight only
     * succeeds for an allowed origin. So possession of the real secret is
     * itself proof the request was not a drive-by.
     */
    record InternalTokenRequestMatcher(InternalServiceToken internalServiceToken)
            implements org.springframework.security.web.util.matcher.RequestMatcher {
        @Override
        public boolean matches(HttpServletRequest request) {
            return internalServiceToken.isValid(request.getHeader("X-Internal-Token"));
        }
    }
}
