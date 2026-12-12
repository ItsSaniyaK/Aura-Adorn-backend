package com.earrings.authservice.repository;

import com.earrings.authservice.entity.Auth;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface AuthRepository extends JpaRepository<Auth, Long> {

    /** Used by the JWT filter to confirm the session has not been revoked. */
    Optional<Auth> findByToken(String token);

    /** Logging out clears every session this user has. */
    long deleteByUserid(Long userid);

    /** Housekeeping: drop rows for sessions that expired long ago. */
    @Transactional
    long deleteByExpiredAtBefore(LocalDateTime cutoff);
}
