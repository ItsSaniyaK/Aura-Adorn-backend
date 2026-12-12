package com.earrings.orderservice.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * Body of PUT /api/orders/{orderId}/status
 *
 * ACCEPTED ONLY FROM payment-service (X-Internal-Token) or an ADMIN.
 *
 * A customer must never be able to POST {"status":"SUCCESS"} here -- that
 * would be a "mark my own order paid" button and a free-jewellery bug. The
 * rule is enforced in OrderController and again in the service.
 */
@Getter
@Setter
public class UpdateOrderStatusRequest {

    /** CREATED, SUCCESS or FAILED. */
    @NotNull(message = "Please provide an order status")
    private String status;

    @Size(max = 100, message = "Razorpay order id is too long")
    private String razorpayOrderId;

    @Size(max = 100, message = "Razorpay payment id is too long")
    private String razorpayPaymentId;
}
