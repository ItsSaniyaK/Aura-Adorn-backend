package com.earrings.productservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * Maps to the `auth` table -- one row per issued, not-yet-revoked JWT.
 *
 * Keeping the token server-side (instead of trusting the cookie blindly)
 * is what makes logout real: the row is deleted, and every service that
 * checks this table immediately rejects that token.
 */
@Entity
@Table(name = "auth")
@Getter
@Setter
@ToString(of = { "tid", "userid", "createdAt", "expiredAt" })
public class Auth {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "tid")
    private Long tid;

    @Column(name = "userid", nullable = false)
    private Long userid;

    /** The signed JWT. Stored so it can be revoked. */
    @Column(name = "token", nullable = false, columnDefinition = "TEXT")
    private String token;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "expired_at", nullable = false)
    private LocalDateTime expiredAt;

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }

    public boolean isExpired() {
        return expiredAt != null && expiredAt.isBefore(LocalDateTime.now());
    }
}
