package com.earrings.orderservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

/**
 * Entry point for the ORDER SERVICE.
 *
 * Responsibility: turn a customer's cart into an order, record the line
 * items, and own the order lifecycle.
 *
 *   cart -> CREATE ORDER -> order_items -> (payment-service decides)
 *        -> SUCCESS  cart is emptied
 *        -> FAILED   cart is kept so the customer can retry
 *
 * Only payment-service (with the internal token) or an ADMIN may move an
 * order to SUCCESS. A customer cannot mark their own order paid.
 */
@SpringBootApplication
public class OrderServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrderServiceApplication.class, args);
    }

    /** Used to call cart-service. Timeouts are mandatory in production. */
    @Bean
    public RestTemplate restTemplate(RestTemplateBuilder builder) {
        return builder
                .setConnectTimeout(Duration.ofSeconds(3))
                .setReadTimeout(Duration.ofSeconds(5))
                .build();
    }
}
