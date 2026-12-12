package com.earrings.productservice.repository;

import com.earrings.productservice.entity.Auth;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

/**
 * The single read/write handle on the `auth` table that every service
 * shares. It exists so {@code JwtAuthenticationFilter} can answer one
 * question cheaply: "is this token still a live session?"
 */
@Repository
public interface AuthSessionRepository extends JpaRepository<Auth, Long> {

    /**
     * Existence check instead of loading the whole row (the token column is
     * TEXT). Runs on every authenticated request when
     * app.jwt.validate-session=true, which is what makes logout instant.
     */
    @Query("select count(a) > 0 from Auth a where a.token = :token and a.expiredAt > :now")
    boolean isSessionActive(@Param("token") String token, @Param("now") LocalDateTime now);
}
