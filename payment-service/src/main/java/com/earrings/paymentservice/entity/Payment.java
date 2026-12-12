package com.earrings.paymentservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Maps to the `payment` table -- one row per payment attempt.
 *
 * The `result` column uses the numeric convention the brief asks for:
 *
 *      1  =  SUCCESS
 *      0  =  FAILURE
 *
 * That 1/0 flag is translated into the order's textual status
 * (SUCCESS / FAILED) by order-service, which owns the order.
 */
@Entity
@Table(name = "payment")
@Getter
@Setter
@ToString(of = { "payid", "oid", "razorpayOrderId", "amount", "result" })
public class Payment {

    /** The value stored when a payment succeeded. */
    public static final int RESULT_SUCCESS = 1;
    /** The value stored when a payment failed or could not be verified. */
    public static final int RESULT_FAILURE = 0;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "payid")
    private Long payid;

    /** Our order id (orders.oid). */
    @Column(name = "oid", nullable = false)
    private Long oid;

    @Column(name = "userid", nullable = false)
    private Long userid;

    @Column(name = "amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Column(name = "currency", nullable = false, length = 10)
    private String currency = "INR";

    @Column(name = "razorpay_order_id", nullable = false, length = 100)
    private String razorpayOrderId;

    @Column(name = "razorpay_payment_id", length = 100)
    private String razorpayPaymentId;

    /** 1 = SUCCESS, 0 = FAILURE. */
    @Column(name = "result", nullable = false)
    private Integer result = RESULT_FAILURE;

    @Column(name = "failure_reason", length = 255)
    private String failureReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }

    public boolean isSuccessful() {
        return result != null && result == RESULT_SUCCESS;
    }

    public String resultText() {
        return isSuccessful() ? "SUCCESS" : "FAILURE";
    }
}
