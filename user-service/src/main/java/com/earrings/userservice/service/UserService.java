package com.earrings.userservice.service;

import com.earrings.userservice.dto.RegisterRequest;
import com.earrings.userservice.dto.UpdateUserRequest;
import com.earrings.userservice.dto.UserResponse;

/**
 * Business rules for the user-service. Implemented by UserServiceImpl.
 */
public interface UserService {

    /**
     * Creates a CUSTOMER. Rejects the request with 409 if the email is
     * already registered. Password is BCrypt-hashed before it is saved.
     */
    UserResponse register(RegisterRequest request);

    /** @throws com.earrings.userservice.exception.ResourceNotFoundException if absent */
    UserResponse getById(Long userid);

    /** Rejects the request with 409 if the new email belongs to someone else. */
    UserResponse update(Long userid, UpdateUserRequest request);

    /** Promotes a CUSTOMER to ADMIN. Only reachable from an ADMIN context. */
    UserResponse changeRole(Long userid, String role);
}
