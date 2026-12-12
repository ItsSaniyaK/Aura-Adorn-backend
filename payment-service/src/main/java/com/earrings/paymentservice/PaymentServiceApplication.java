package com.earrings.paymentservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

/**
 * Entry point for the PAYMENT SERVICE.
 *
 * Responsibility: Razorpay, nothing else.
 *
 *   1. create a Razorpay order for an existing order id
 *   2. verify the response Razorpay's checkout hands back
 *   3. record the result (1 = SUCCESS, 0 = FAILURE)
 *   4. tell order-service which way it went
 *
 * The secret key is read from the environment and never leaves this
 * process. The browser only ever receives the public key id.
 */
@SpringBootApplication
public class PaymentServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(PaymentServiceApplication.class, args);
    }

    /** Used for the Razorpay API and the call to order-service. */
    @Bean
    public RestTemplate restTemplate(RestTemplateBuilder builder) {
        return builder
                .setConnectTimeout(Duration.ofSeconds(5))
                .setReadTimeout(Duration.ofSeconds(10))
                .build();
    }
}
