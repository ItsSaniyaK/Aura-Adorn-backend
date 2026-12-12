package com.earrings.userservice.service.impl;

import com.earrings.userservice.dto.RegisterRequest;
import com.earrings.userservice.dto.UpdateUserRequest;
import com.earrings.userservice.dto.UserResponse;
import com.earrings.userservice.entity.Role;
import com.earrings.userservice.entity.User;
import com.earrings.userservice.exception.DuplicateEmailException;
import com.earrings.userservice.exception.InvalidRoleException;
import com.earrings.userservice.exception.ResourceNotFoundException;
import com.earrings.userservice.repository.UserRepository;
import com.earrings.userservice.service.UserService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserServiceImpl(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = normaliseEmail(request.getEmail());

        // Check first for a friendly 409 message. The UNIQUE index on
        // `email` is still the real guarantee -- two simultaneous
        // registrations can both pass this check, and the second insert
        // then fails at the database level (see DataIntegrityViolationException
        // handling in GlobalExceptionHandler).
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateEmailException("An account with this email already exists.");
        }

        User user = new User();
        user.setUsername(request.getUsername().trim());
        user.setEmail(email);
        // The ONLY place a password is ever written. BCrypt, never plain text.
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setPhNo(normalisePhone(request.getPhNo()));
        user.setAddress(request.getAddress().trim());
        user.setRole(Role.CUSTOMER);   // default role, per spec

        return UserResponse.from(userRepository.save(user));
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getById(Long userid) {
        return UserResponse.from(findOrThrow(userid));
    }

    @Override
    @Transactional
    public UserResponse update(Long userid, UpdateUserRequest request) {
        User user = findOrThrow(userid);
        String newEmail = normaliseEmail(request.getEmail());

        boolean emailChanged = !newEmail.equalsIgnoreCase(user.getEmail());
        if (emailChanged && userRepository.existsByEmailIgnoreCase(newEmail)) {
            throw new DuplicateEmailException("This email is already registered to another account.");
        }

        user.setUsername(request.getUsername().trim());
        user.setEmail(newEmail);
        user.setPhNo(normalisePhone(request.getPhNo()));
        user.setAddress(request.getAddress().trim());

        // Password change is optional: only re-hash when the user actually
        // sent a new one.
        if (StringUtils.hasText(request.getPassword())) {
            user.setPassword(passwordEncoder.encode(request.getPassword()));
        }

        return UserResponse.from(userRepository.save(user));
    }

    @Override
    @Transactional
    public UserResponse changeRole(Long userid, String role) {
        Role newRole;
        try {
            newRole = Role.valueOf(role.trim().toUpperCase());
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new InvalidRoleException("Role must be either CUSTOMER or ADMIN.");
        }

        User user = findOrThrow(userid);
        user.setRole(newRole);
        return UserResponse.from(userRepository.save(user));
    }

    // ------------------------------------------------------------------
    //  helpers
    // ------------------------------------------------------------------

    private User findOrThrow(Long userid) {
        return userRepository.findById(userid)
                .orElseThrow(() -> new ResourceNotFoundException("No user found with id " + userid));
    }

    private String normaliseEmail(String email) {
        return email.trim().toLowerCase();
    }

    /** Strips spaces/dashes and a leading +91 so "+91 98765 43210" and
     *  "9876543210" are stored identically. */
    private String normalisePhone(String phone) {
        String digits = phone.replaceAll("[\\s-]", "");
        if (digits.startsWith("+91")) {
            digits = digits.substring(3);
        } else if (digits.startsWith("91") && digits.length() == 12) {
            digits = digits.substring(2);
        }
        return digits;
    }
}
