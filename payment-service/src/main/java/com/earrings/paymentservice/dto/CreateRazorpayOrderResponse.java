package com.earrings.paymentservice.dto;

import java.math.BigDecimal;

/**
 * What the browser needs to open the Razorpay checkout popup.
 *
 * This is the ONLY Razorpay value the frontend ever receives, and it is
 * the public key id. The secret key never appears in any response, and
 * this object has no field that could hold one.
 *
 * The React code passes these straight into
 * window.Razorpay(options) and listens for the callback.
 */
public class CreateRazorpayOrderResponse {

    private String razorpayOrderId;
    private String razorpayKeyId;
    private BigDecimal amount;
    private String currency;
    private String brandName;
    private String receipt;
    private Long orderId;

    public CreateRazorpayOrderResponse(String razorpayOrderId, String razorpayKeyId,
                                       BigDecimal amount, String currency,
                                       String brandName, String receipt) {
        this.razorpayOrderId = razorpayOrderId;
        this.razorpayKeyId = razorpayKeyId;
        this.amount = amount;
        this.currency = currency;
        this.brandName = brandName;
        this.receipt = receipt;
    }

    public CreateRazorpayOrderResponse withOrderId(Long orderId) {
        this.orderId = orderId;
        return this;
    }

    public String getRazorpayOrderId() {
        return razorpayOrderId;
    }

    public String getRazorpayKeyId() {
        return razorpayKeyId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public String getBrandName() {
        return brandName;
    }

    public String getReceipt() {
        return receipt;
    }

    public Long getOrderId() {
        return orderId;
    }
}
