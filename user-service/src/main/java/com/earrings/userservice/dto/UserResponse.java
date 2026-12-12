package com.earrings.userservice.dto;

import com.earrings.userservice.entity.Role;
import com.earrings.userservice.entity.User;

import java.time.LocalDateTime;

/**
 * The ONLY shape in which a user is ever returned by an API.
 *
 * There is no password field here at all, which makes it impossible for
 * a BCrypt hash to be serialised into a response by accident.
 *
 * The private all-args constructor is the single place where a
 * {@link User} entity is converted, so nothing can bypass this.
 */
public class UserResponse {

    private Long userid;
    private String username;
    private String email;
    private String phNo;
    private String address;
    private Role role;
    private LocalDateTime createdAt;

    private UserResponse(Long userid, String username, String email, String phNo,
                         String address, Role role, LocalDateTime createdAt) {
        this.userid = userid;
        this.username = username;
        this.email = email;
        this.phNo = phNo;
        this.address = address;
        this.role = role;
        this.createdAt = createdAt;
    }

    public static UserResponse from(User user) {
        return new UserResponse(
                user.getUserid(),
                user.getUsername(),
                user.getEmail(),
                user.getPhNo(),
                user.getAddress(),
                user.getRole(),
                user.getCreatedAt()
        );
    }

    public Long getUserid() {
        return userid;
    }

    public String getUsername() {
        return username;
    }

    public String getEmail() {
        return email;
    }

    public String getPhNo() {
        return phNo;
    }

    public String getAddress() {
        return address;
    }

    public Role getRole() {
        return role;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
