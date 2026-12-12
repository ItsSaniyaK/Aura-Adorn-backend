package com.earrings.paymentservice.service;

import com.earrings.paymentservice.dto.CreatePaymentOrderRequest;
import com.earrings.paymentservice.dto.CreateRazorpayOrderResponse;
import com.earrings.paymentservice.dto.VerifyPaymentRequest;
import com.earrings.paymentservice.dto.VerifyPaymentResponse;

/**
 * Payment rules.
 */
public interface PaymentService {

    /**
     * Creates a Razorpay order for an existing order id.
     *
     * The amount is read from the database, not from the request, and the
     * order must belong to the caller and still be awaiting payment.
     */
    CreateRazorpayOrderResponse createRazorpayOrder(Long userid, CreatePaymentOrderRequest request);

    /**
     * Verifies the signature Razorpay produced, records the outcome, and
     * moves the order to SUCCESS or FAILED.
     *
     * @return the result. {@code verified} is false whenever the signature
     *         did not check out -- there is no shortcut to a success.
     */
    VerifyPaymentResponse verify(Long userid, VerifyPaymentRequest request);
}
