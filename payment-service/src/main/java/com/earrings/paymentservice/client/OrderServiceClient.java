package com.earrings.paymentservice.client;

import com.earrings.paymentservice.config.InternalServiceToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

/**
 * Tells order-service how a payment ended.
 *
 *   result 1  ->  PUT /api/orders/{id}/status  {"status":"SUCCESS"}
 *   result 0  ->  PUT /api/orders/{id}/status  {"status":"FAILED"}
 *
 * order-service is the only component that may write an order status, so
 * the mapping from 1/0 to SUCCESS/FAILED happens here, at the edge.
 *
 * The call identifies itself with X-Internal-Token because it is acting
 * for the customer rather than as one.
 */
@Component
public class OrderServiceClient {

    private static final Logger log = LoggerFactory.getLogger(OrderServiceClient.class);

    private final RestTemplate restTemplate;
    private final InternalServiceToken internalServiceToken;

    @Value("${app.order.service-url}")
    private String orderServiceUrl;

    public OrderServiceClient(RestTemplate restTemplate, InternalServiceToken internalServiceToken) {
        this.restTemplate = restTemplate;
        this.internalServiceToken = internalServiceToken;
    }

    /**
     * @param result 1 = SUCCESS, 0 = FAILURE
     * @return true when order-service accepted the update
     */
    public boolean updateOrderStatus(Long orderId,
                                     int result,
                                     String razorpayOrderId,
                                     String razorpayPaymentId) {
        String url = orderServiceUrl + "/api/orders/" + orderId + "/status";

        Map<String, Object> body = new HashMap<>();
        body.put("status", result == 1 ? "SUCCESS" : "FAILED");
        body.put("razorpayOrderId", razorpayOrderId);
        body.put("razorpayPaymentId", razorpayPaymentId);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        String token = internalServiceToken.currentToken();
        if (token != null) {
            headers.set("X-Internal-Token", token);
        }

        try {
            restTemplate.exchange(url, HttpMethod.PUT, new HttpEntity<>(body, headers), String.class);
            log.info("Order {} marked {} (payment result {})", orderId, body.get("status"), result);
            return true;
        } catch (RestClientException ex) {
            // The payment record in this service is already saved, so the
            // money trail is intact; only the order header is behind.
            log.error("Could not update order {} to {}: {}",
                    orderId, body.get("status"), ex.getMessage());
            return false;
        }
    }
}
