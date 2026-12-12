package com.earrings.orderservice.client;

import com.earrings.orderservice.config.InternalServiceToken;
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

/**
 * The one outbound HTTP call order-service makes: asking cart-service to
 * empty the cart once a payment has been verified.
 *
 * cart-service owns the `cart` table, so it is the only component allowed
 * to delete those rows. order-service identifies itself with the shared
 * X-Internal-Token because it is acting for a customer, not as one.
 *
 * A failure here is logged and swallowed on purpose. The payment already
 * succeeded and the order is already SUCCESS -- failing the whole
 * operation because a cosmetic clean-up call timed out would tell the
 * customer their purchase failed when it did not. The customer can also
 * empty the cart themselves.
 */
@Component
public class CartServiceClient {

    private static final Logger log = LoggerFactory.getLogger(CartServiceClient.class);

    private final RestTemplate restTemplate;
    private final InternalServiceToken internalServiceToken;

    @Value("${app.cart.service-url}")
    private String cartServiceUrl;

    public CartServiceClient(RestTemplate restTemplate, InternalServiceToken internalServiceToken) {
        this.restTemplate = restTemplate;
        this.internalServiceToken = internalServiceToken;
    }

    /** @return true when cart-service confirmed the cart is empty */
    public boolean clearCart(Long userid) {
        String url = cartServiceUrl + "/api/cart/clear/" + userid;

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        String token = internalServiceToken.currentToken();
        if (token != null) {
            headers.set("X-Internal-Token", token);
        }

        try {
            restTemplate.exchange(url, HttpMethod.DELETE, new HttpEntity<>(headers), String.class);
            log.info("Cart cleared for user {} after a successful payment", userid);
            return true;
        } catch (RestClientException ex) {
            log.error("Could not clear the cart for user {} via {}. "
                    + "The order is unaffected; the customer can empty the cart manually. Cause: {}",
                    userid, url, ex.getMessage());
            return false;
        }
    }
}
