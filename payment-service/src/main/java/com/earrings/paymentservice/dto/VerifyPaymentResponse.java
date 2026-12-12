package com.earrings.paymentservice.dto;

import java.math.BigDecimal;

/**
 * The outcome of a verification attempt.
 *
 * result mirrors the internal convention:
 *      1 = SUCCESS
 *      0 = FAILURE
 *
 * status is the same fact expressed the way order-service stores it
 * (SUCCESS / FAILED). The frontend shows `message`; nothing else should
 * be used to decide whether the purchase went through.
 */
public class VerifyPaymentResponse {

    private boolean verified;
    private int result;
    private String status;
    private String razorpayOrderId;
    private String razorpayPaymentId;
    private Long orderId;
    private BigDecimal amount;
    private String message;

    public VerifyPaymentResponse(boolean verified, int result, String status,
                                 String razorpayOrderId, String razorpayPaymentId,
                                 Long orderId, BigDecimal amount, String message) {
        this.verified = verified;
        this.result = result;
        this.status = status;
        this.razorpayOrderId = razorpayOrderId;
        this.razorpayPaymentId = razorpayPaymentId;
        this.orderId = orderId;
        this.amount = amount;
        this.message = message;
    }

    public boolean isVerified() {
        return verified;
    }

    public int getResult() {
        return result;
    }

    public String getStatus() {
        return status;
    }

    public String getRazorpayOrderId() {
        return razorpayOrderId;
    }

    public String getRazorpayPaymentId() {
        return razorpayPaymentId;
    }

    public Long getOrderId() {
        return orderId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getMessage() {
        return message;
    }
}
