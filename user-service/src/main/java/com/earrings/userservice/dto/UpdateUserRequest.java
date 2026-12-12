package com.earrings.userservice.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * Body of PUT /api/users/{id}
 *
 * The password is intentionally optional -- a user editing their address
 * should not be forced to re-type it. Email and phone are validated the
 * same way as at registration so the data stays clean.
 */
@Getter
@Setter
public class UpdateUserRequest {

    @NotBlank(message = "Username is required")
    @Size(min = 3, max = 60, message = "Username must be between 3 and 60 characters")
    @Pattern(regexp = "^[A-Za-z0-9 _.-]+$",
             message = "Username may only contain letters, numbers, spaces, dot, dash and underscore")
    private String username;

    @NotBlank(message = "Email is required")
    @Email(message = "Please enter a valid email address")
    @Size(max = 190, message = "Email is too long")
    private String email;

    @Size(min = 8, max = 72, message = "Password must be at least 8 characters")
    private String password;

    @NotBlank(message = "Phone number is required")
    @Pattern(regexp = "^(?:\\+?91[-\\s]?)?[6-9]\\d{9}$",
             message = "Please enter a valid 10-digit Indian mobile number")
    private String phNo;

    @NotBlank(message = "Address is required")
    @Size(min = 10, max = 500, message = "Address must be between 10 and 500 characters")
    private String address;
}
