package com.earrings.userservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Entry point for the USER SERVICE.
 *
 * Responsibility: registration + profile CRUD for the `users` table.
 * It does NOT issue tokens -- that is the auth-service's job.
 */
@SpringBootApplication
public class UserServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(UserServiceApplication.class, args);
    }

    /**
     * BCrypt encoder. Every password that enters the system goes through
     * {@code encode()} before it is written to the database, and every
     * login check goes through {@code matches()}. Plain text passwords
     * are never persisted.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
