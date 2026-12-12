package com.earrings.paymentservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * Body of POST /api/payment/verify
 *
 * These are exactly the three values Razorpay's checkout handler gives the
 * browser. They are treated as UNTRUSTED input: the server recomputes
 * HMAC_SHA256(razorpay_order_id + "|" + razorpay_payment_id, key_secret)
 * and compares it with the signature that arrived. A signature the server
 * did not produce is a failed payment, whatever the browser claims.
 */
@Getter
@Setter
public class VerifyPaymentRequest {

    @NotBlank(message = "Missing Razorpay order id")
    @Size(max = 100, message = "Razorpay order id is too long")
    private String razorpayOrderId;

    @NotBlank(message = "Missing Razorpay payment id")
    @Size(max = 100, message = "Razorpay payment id is too long")
    private String razorpayPaymentId;

    @NotBlank(message = "Missing payment signature")
    @Size(max = 200, message = "Payment signature is too long")
    private String razorpaySignature;

    /** Which of our orders this belongs to, for the response. */
    @Size(max = 20, message = "Order id is too long")
    private String orderId;
}
