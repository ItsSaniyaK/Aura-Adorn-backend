package com.earrings.paymentservice.security;

import java.security.Principal;

/**
 * The authenticated caller, reconstructed from the JWT by
 * {@link JwtAuthenticationFilter} and stored in the SecurityContext.
 *
 * <p>Controllers must use this instead of a userid taken from the request
 * body or query string -- that is what stops one customer from reading or
 * editing another customer's cart and orders.</p>
 */
public record AuthenticatedUser(
        Long userid,
        String username,
        String email,
        String role
) implements Principal {

    public boolean isAdmin() {
        return "ADMIN".equalsIgnoreCase(role);
    }

    @Override
    public String getName() {
        return email != null ? email : String.valueOf(userid);
    }
}
