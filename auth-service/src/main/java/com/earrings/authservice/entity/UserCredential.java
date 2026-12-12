package com.earrings.authservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

/**
 * A read-only view of the `users` table.
 *
 * WHY THIS EXISTS
 * ---------------
 * user-service owns the `users` table and is the only service that writes
 * to it. auth-service still has to answer "is this password correct?", so
 * it maps the same table with its own entity. Only SELECT statements are
 * ever issued against this class -- the service layer exposes no setter
 * that would let a login path modify a user.
 *
 * The table name matches user-service exactly, so both services always
 * see the same rows.
 */
@Entity
@Table(name = "users")
@Getter
@Setter
@ToString(of = { "userid", "username", "email", "role" })
public class UserCredential {

    @Id
    @Column(name = "userid")
    private Long userid;

    @Column(name = "username")
    private String username;

    @Column(name = "email")
    private String email;

    /** BCrypt hash. Compared with PasswordEncoder.matches(), never returned. */
    @Column(name = "password")
    private String password;

    @Column(name = "ph_no")
    private String phNo;

    @Column(name = "address")
    private String address;

    @Column(name = "role")
    private String role;
}
