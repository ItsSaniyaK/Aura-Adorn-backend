package com.earrings.userservice.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * Body of POST /api/users/register
 *
 * Validation is split on purpose:
 *  - @NotBlank / @Size / @Email reject structurally impossible values
 *    and produce a 400 with a field-level message.
 *  - the extra "isValid" checks that need cross-field logic (for example
 *    "passwords must match") are done in the service layer.
 */
@Getter
@Setter
public class RegisterRequest {

    @NotBlank(message = "Username is required")
    @Size(min = 3, max = 60, message = "Username must be between 3 and 60 characters")
    @Pattern(regexp = "^[A-Za-z0-9 _.-]+$",
             message = "Username may only contain letters, numbers, spaces, dot, dash and underscore")
    private String username;

    @NotBlank(message = "Email is required")
    @Email(message = "Please enter a valid email address")
    @Size(max = 190, message = "Email is too long")
    private String email;

    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 72, message = "Password must be at least 8 characters")
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,72}$",
             message = "Password must contain at least one letter and one number")
    private String password;

    @NotBlank(message = "Phone number is required")
    @Pattern(regexp = "^(?:\\+?91[-\\s]?)?[6-9]\\d{9}$",
             message = "Please enter a valid 10-digit Indian mobile number")
    private String phNo;

    @NotBlank(message = "Address is required")
    @Size(min = 10, max = 500, message = "Address must be between 10 and 500 characters")
    private String address;
}
