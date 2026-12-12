package com.earrings.paymentservice.controller;

import com.earrings.paymentservice.client.RazorpayClient;
import com.earrings.paymentservice.dto.ApiResponse;
import com.earrings.paymentservice.dto.CreatePaymentOrderRequest;
import com.earrings.paymentservice.dto.CreateRazorpayOrderResponse;
import com.earrings.paymentservice.dto.VerifyPaymentRequest;
import com.earrings.paymentservice.dto.VerifyPaymentResponse;
import com.earrings.paymentservice.entity.Payment;
import com.earrings.paymentservice.exception.PaymentAccessDeniedException;
import com.earrings.paymentservice.repository.PaymentRepository;
import com.earrings.paymentservice.security.AuthenticatedUser;
import com.earrings.paymentservice.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * payment-service HTTP API.
 *
 *  GET  /api/payment/config          public  key id + brand (no secret)
 *  POST /api/payment/create-order    auth    open the Razorpay checkout
 *  POST /api/payment/verify          auth    confirm what Razorpay returned
 *  GET  /api/payment/order/{orderId} auth    payment record for an order
 *
 * Every endpoint derives the user id from the JWT. There is no way to ask
 * this service to pay for, or read the payment of, another account.
 */
@RestController
@RequestMapping("/api/payment")
public class PaymentController {

    private final PaymentService paymentService;
    private final PaymentRepository paymentRepository;
    private final RazorpayClient razorpayClient;

    @Value("${app.razorpay.brand-name:Aura Adorn}")
    private String brandName;

    public PaymentController(PaymentService paymentService,
                             PaymentRepository paymentRepository,
                             RazorpayClient razorpayClient) {
        this.paymentService = paymentService;
        this.paymentRepository = paymentRepository;
        this.razorpayClient = razorpayClient;
    }

    /**
     * Public so the storefront can show the checkout button.
     *
     * Returns the PUBLIC key id only. The secret key is not a field of this
     * response and is never serialised anywhere in this service.
     */
    @GetMapping("/config")
    public ResponseEntity<ApiResponse<Map<String, Object>>> config() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("keyId", razorpayClient.getKeyId());
        data.put("brandName", brandName);
        data.put("configured", razorpayClient.isConfigured());
        return ResponseEntity.ok(ApiResponse.ok("Payment configuration fetched.", data));
    }

    @PostMapping("/create-order")
    public ResponseEntity<ApiResponse<CreateRazorpayOrderResponse>> createOrder(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody CreatePaymentOrderRequest request) {
        CreateRazorpayOrderResponse razorpayOrder = paymentService.createRazorpayOrder(user.userid(), request);
        return ResponseEntity.ok(ApiResponse.ok("Payment started.", razorpayOrder));
    }

    /**
     * Server-side verification. The HTTP status is 200 either way -- a
     * failed payment is a normal business outcome, not a server error --
     * and `data.verified` is what says which one it was.
     */
    @PostMapping("/verify")
    public ResponseEntity<ApiResponse<VerifyPaymentResponse>> verify(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody VerifyPaymentRequest request) {
        VerifyPaymentResponse result = paymentService.verify(user.userid(), request);
        return ResponseEntity.ok(ApiResponse.ok(result.getMessage(), result));
    }

    @GetMapping("/order/{orderId}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> statusForOrder(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long orderId) {

        Payment payment = paymentRepository.findFirstByOidOrderByPayidDesc(orderId)
                .orElseThrow(() -> new com.earrings.paymentservice.exception.ResourceNotFoundException(
                        "No payment recorded for that order yet."));

        if (!user.isAdmin() && !payment.getUserid().equals(user.userid())) {
            throw new PaymentAccessDeniedException("You can only view your own payments.");
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("orderId", payment.getOid());
        data.put("amount", payment.getAmount());
        data.put("currency", payment.getCurrency());
        data.put("razorpayOrderId", payment.getRazorpayOrderId());
        data.put("razorpayPaymentId", payment.getRazorpayPaymentId());
        data.put("result", payment.getResult());            // 1 = SUCCESS, 0 = FAILURE
        data.put("status", payment.resultText());
        data.put("createdAt", payment.getCreatedAt());

        return ResponseEntity.ok(ApiResponse.ok("Payment status fetched.", data));
    }
}
