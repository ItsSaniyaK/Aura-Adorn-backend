package com.earrings.authservice.repository;

import com.earrings.authservice.entity.UserCredential;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Read-only access to the `users` table (owned by user-service).
 * The login flow needs the BCrypt hash, which is the only reason this
 * repository exists.
 */
@Repository
public interface UserCredentialRepository extends JpaRepository<UserCredential, Long> {

    /** The login form accepts either the email or the username. */
    Optional<UserCredential> findByEmailIgnoreCase(String identifier);

    Optional<UserCredential> findByUsernameIgnoreCase(String identifier);
}
