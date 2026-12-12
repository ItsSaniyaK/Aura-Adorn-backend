package com.earrings.authservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * Body of POST /api/auth/login
 *
 * {@code identifier} accepts either the registered email address or the
 * username -- the login page only has one field for both.
 */
@Getter
@Setter
public class LoginRequest {

    @NotBlank(message = "Please enter your email or username")
    @Size(max = 190, message = "That is too long to be an email or username")
    private String identifier;

    @NotBlank(message = "Please enter your password")
    @Size(max = 72, message = "That is too long to be a password")
    private String password;
}
