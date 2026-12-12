package com.earrings.orderservice.dto;

import java.math.BigDecimal;

/**
 * Returned by POST /api/orders/create -- everything checkout needs to open
 * the Razorpay popup.
 *
 * The amount comes from the server's own sum of the order lines, NOT from
 * the request. payment-service re-checks it before creating the Razorpay
 * order, so a tampered amount cannot survive to the gateway.
 */
public class CreateOrderResponse {

    private Long orderId;
    private BigDecimal amount;
    private String currency;
    private String status;
    private String message;

    public CreateOrderResponse(Long orderId, BigDecimal amount, String currency,
                               String status, String message) {
        this.orderId = orderId;
        this.amount = amount;
        this.currency = currency;
        this.status = status;
        this.message = message;
    }

    public Long getOrderId() {
        return orderId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public String getStatus() {
        return status;
    }

    public String getMessage() {
        return message;
    }
}
