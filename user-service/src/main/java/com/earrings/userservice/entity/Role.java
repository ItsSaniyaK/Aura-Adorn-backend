package com.earrings.userservice.entity;

/**
 * Roles understood by the whole platform.
 *
 * CUSTOMER - default role assigned on registration. Can browse products,
 *            manage their own cart, place orders and make payments.
 * ADMIN    - full catalogue control (create/update/delete products and
 *            categories). Assigned manually or by a seed script.
 */
public enum Role {
    CUSTOMER,
    ADMIN
}
