package com.earrings.productservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point for the PRODUCT SERVICE.
 *
 * Responsibility: the catalogue -- categories, products and the multiple
 * images that belong to each product.
 *
 * Reads are public (any visitor can browse). Writes are restricted to
 * ADMIN by Spring Security (see config/SecurityConfig).
 */
@SpringBootApplication
public class ProductServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ProductServiceApplication.class, args);
    }
}
