package com.earrings.cartservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point for the CART SERVICE.
 *
 * Responsibility: the shopping cart of the signed-in customer.
 *
 * Security rule that shapes the whole service: the owner of a cart is
 * always taken from the verified JWT, never from a request body or a
 * URL path. `/api/cart/{userid}` exists for the admin view, but a
 * customer asking for someone else's id is rejected with 403.
 */
@SpringBootApplication
public class CartServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CartServiceApplication.class, args);
    }
}
