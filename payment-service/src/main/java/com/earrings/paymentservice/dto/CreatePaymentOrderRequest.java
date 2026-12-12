package com.earrings.paymentservice.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

/**
 * Body of POST /api/payment/create-order
 *
 * Only the ORDER id is accepted. The amount is looked up from the database
 * by order-service's own total, because a client that can choose its own
 * amount can charge itself one rupee.
 */
@Getter
@Setter
public class CreatePaymentOrderRequest {

    @NotNull(message = "Please provide an order id")
    @Positive(message = "Order id must be a positive number")
    private Long orderId;
}
