package com.earrings.userservice.controller;

import com.earrings.userservice.config.InternalServiceToken;
import com.earrings.userservice.dto.ApiResponse;
import com.earrings.userservice.dto.RegisterRequest;
import com.earrings.userservice.dto.UpdateUserRequest;
import com.earrings.userservice.dto.UserResponse;
import com.earrings.userservice.exception.UserAccessDeniedException;
import com.earrings.userservice.security.AuthenticatedUser;
import com.earrings.userservice.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * user-service HTTP API.
 *
 *  POST /api/users/register      public  -- create a CUSTOMER
 *  GET  /api/users/{id}          owner   -- profile (password never included)
 *  PUT  /api/users/{id}          owner   -- update profile
 *  PUT  /api/users/{id}/role     internal -- promote to ADMIN, requires the
 *                                  X-Internal-Token header
 *
 * A profile is personal data -- email, mobile number, street address -- so
 * the id in the path is NOT an authorisation. The caller is taken from the
 * JWT via @AuthenticationPrincipal, and the two are compared on every
 * request. Changing the number in the URL therefore gets a 403, not
 * somebody else's address.
 *
 * The internal role change skips the owner check deliberately: it is not a
 * user operation at all. It is guarded by a constant-time comparison of a
 * secret that only the platform holds, which a browser never sends.
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;
    private final InternalServiceToken internalServiceToken;

    public UserController(UserService userService, InternalServiceToken internalServiceToken) {
        this.userService = userService;
        this.internalServiceToken = internalServiceToken;
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<UserResponse>> register(@Valid @RequestBody RegisterRequest request) {
        UserResponse created = userService.register(request);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Account created successfully. Please log in.", created));
    }

    @GetMapping("/{userid}")
    public ResponseEntity<ApiResponse<UserResponse>> getById(@PathVariable Long userid,
                                                            @AuthenticationPrincipal AuthenticatedUser caller) {
        requireOwnership(caller, userid);
        return ResponseEntity.ok(ApiResponse.ok("User fetched.", userService.getById(userid)));
    }

    @PutMapping("/{userid}")
    public ResponseEntity<ApiResponse<UserResponse>> update(@PathVariable Long userid,
                                                            @AuthenticationPrincipal AuthenticatedUser caller,
                                                            @Valid @RequestBody UpdateUserRequest request) {
        requireOwnership(caller, userid);
        return ResponseEntity.ok(ApiResponse.ok("Profile updated successfully.", userService.update(userid, request)));
    }

    @PutMapping("/{userid}/role")
    public ResponseEntity<ApiResponse<UserResponse>> changeRole(@PathVariable Long userid,
                                                                 @RequestParam(required = false) String role,
                                                                 @RequestBody(required = false) java.util.Map<String, String> body,
                                                                 @RequestHeader(name = "X-Internal-Token", required = false) String internalToken) {
        // A browser client must never be able to grant itself ADMIN.
        if (!internalServiceToken.isValid(internalToken)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error("You are not allowed to perform this action.", "Forbidden"));
        }
        String effectiveRole = (body != null && body.containsKey("role")) ? body.get("role") : role;
        if (effectiveRole == null || effectiveRole.isBlank()) {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error("Role is required.", "Bad Request"));
        }
        return ResponseEntity.ok(ApiResponse.ok("Role updated.", userService.changeRole(userid, effectiveRole.trim())));
    }

    /**
     * The ownership check. An ADMIN may read and edit any profile (that is
     * what an administrator is for); everyone else may touch only their own.
     *
     * SecurityConfig has already guaranteed that a JWT is present, so
     * `caller` is never null here -- but the null check is kept so that a
     * future permitAll on this route fails closed rather than throwing a
     * NullPointerException that would surface as a 500.
     */
    private void requireOwnership(AuthenticatedUser caller, Long userid) {
        if (caller == null) {
            throw new UserAccessDeniedException("Please sign in to view this profile.");
        }
        if (!caller.isAdmin() && !caller.userid().equals(userid)) {
            throw new UserAccessDeniedException("You can only view or change your own profile.");
        }
    }
}
