package com.earrings.paymentservice.client;

import com.earrings.paymentservice.entity.RazorpayOrder;
import com.earrings.paymentservice.exception.PaymentGatewayException;
import com.fasterxml.jackson.databind.ObjectMapper;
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

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Everything that talks to Razorpay.
 *
 * Two operations, both over HTTPS:
 *
 *  createOrder()  POST /v1/orders with HTTP Basic auth
 *                 (key_id as the user, key_secret as the password)
 *
 *  verifySignature()  the official server-side check --
 *                 expected = HMAC_SHA256(order_id + "|" + payment_id, secret)
 *                 and it must equal the signature the browser sent back.
 *
 * WHY THE SIGNATURE CHECK IS THE WHOLE POINT
 * ------------------------------------------
 * The browser can say anything. Only a value produced with the secret key
 * proves Razorpay really took the money. So a mismatch is treated as a
 * FAILED payment and the order is marked FAILED -- there is no code path
 * that returns "success" without the signature verifying.
 */
@Component
public class RazorpayClient {

    private static final Logger log = LoggerFactory.getLogger(RazorpayClient.class);
    private static final String HMAC_SHA256 = "HmacSHA256";

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${app.razorpay.key-id:}")
    private String keyId;

    @Value("${app.razorpay.key-secret:}")
    private String keySecret;

    @Value("${app.razorpay.base-url:https://api.razorpay.com/v1}")
    private String baseUrl;

    public RazorpayClient(RestTemplate restTemplate, ObjectMapper objectMapper) {
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
    }

    public boolean isConfigured() {
        return keyId != null && !keyId.isBlank() && keySecret != null && !keySecret.isBlank();
    }

    public String getKeyId() {
        return keyId;
    }

    /**
     * Creates a Razorpay order.
     *
     * @param amountInRupees our order total, converted to paise here because
     *                       the Razorpay API expects the smallest unit
     * @param receipt        human-readable reference shown in the dashboard
     * @param notes          key/value pairs echoed back on the dashboard
     */
    public RazorpayOrder createOrder(BigDecimal amountInRupees, String currency,
                                     String receipt, Map<String, String> notes) {
        requireConfigured();

        long amountInPaise = amountInRupees
                .multiply(BigDecimal.valueOf(100))
                .setScale(0, java.math.RoundingMode.HALF_UP)
                .longValueExact();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("amount", amountInPaise);
        body.put("currency", currency);
        body.put("receipt", receipt);
        body.put("notes", notes);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        // Basic auth: the key id is the username, the secret is the password.
        headers.set(HttpHeaders.AUTHORIZATION, basicAuthHeader());

        try {
            String responseBody = restTemplate.postForObject(
                    baseUrl + "/orders",
                    new HttpEntity<>(body, headers),
                    String.class);

            log.info("Razorpay order created for receipt {}", receipt);
            return objectMapper.readValue(responseBody, RazorpayOrder.class);

        } catch (RestClientException ex) {
            // The message from Razorpay can contain account detail, so only
            // a generic message goes to the customer.
            log.error("Razorpay order creation failed for receipt {}: {}",
                    receipt, ex.getMessage());
            throw new PaymentGatewayException(
                    "We could not start the payment right now. Please try again in a moment.");
        } catch (Exception ex) {
            log.error("Could not read the Razorpay response for receipt {}", receipt, ex);
            throw new PaymentGatewayException(
                    "We could not start the payment right now. Please try again in a moment.");
        }
    }

    /**
     * Razorpay's official verification, done entirely on the server.
     *
     * @return true only when the recomputed HMAC matches, byte for byte
     */
    public boolean verifySignature(String razorpayOrderId,
                                   String razorpayPaymentId,
                                   String signature) {
        if (!isConfigured()) {
            log.error("Payment verification attempted with no Razorpay secret configured");
            return false;
        }
        if (razorpayOrderId == null || razorpayPaymentId == null || signature == null) {
            return false;
        }

        String payload = razorpayOrderId + "|" + razorpayPaymentId;
        String expected = hmacSha256Hex(payload, keySecret);

        // Constant-time comparison: a fast "first differing character" exit
        // would leak the correct signature one byte at a time.
        return java.security.MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                signature.trim().toLowerCase().getBytes(StandardCharsets.UTF_8));
    }

    private String hmacSha256Hex(String payload, String secret) {
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_SHA256));
            byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return toHex(digest);
        } catch (NoSuchAlgorithmException | InvalidKeyException ex) {
            log.error("Could not compute the Razorpay signature", ex);
            return "";
        }
    }

    private String toHex(byte[] bytes) {
        StringBuilder hex = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            hex.append(Character.forDigit((b >> 4) & 0xF, 16));
            hex.append(Character.forDigit(b & 0xF, 16));
        }
        return hex.toString();
    }

    private String basicAuthHeader() {
        String credentials = keyId + ":" + keySecret;
        return "Basic " + Base64.getEncoder()
                .encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }

    private void requireConfigured() {
        if (!isConfigured()) {
            log.error("RAZORPAY_KEY_ID / RAZORPAY_KEY_SECRET are not set on this service");
            throw new PaymentGatewayException(
                    "Payments are not available at the moment. Please contact support.");
        }
    }
}
