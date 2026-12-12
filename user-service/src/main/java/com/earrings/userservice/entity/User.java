package com.earrings.userservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * Maps to the `users` table.
 *
 * The physical table is called `users` (not `user`) because `user` is a
 * reserved word in MySQL 8. Columns follow the required names:
 * userid, username, email, password, ph_no, address, role.
 *
 * NOTE: this entity is deliberately not exposed directly by any
 * controller. Controllers always return {@code UserResponse}, which has
 * no password field -- so a hash can never leak into an API response.
 */
@Entity
@Table(name = "users")
@Getter
@Setter
@ToString(of = { "userid", "username", "email", "phNo", "role" })
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "userid")
    private Long userid;

    @Column(name = "username", nullable = false, length = 100)
    private String username;

    @Column(name = "email", nullable = false, unique = true, length = 190)
    private String email;

    /** BCrypt hash. Never send this to a client. */
    @Column(name = "password", nullable = false, length = 100)
    private String password;

    @Column(name = "ph_no", nullable = false, length = 20)
    private String phNo;

    @Column(name = "address", nullable = false, length = 500)
    private String address;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private Role role = Role.CUSTOMER;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
