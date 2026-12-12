package com.earrings.paymentservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;

/**
 * READ-ONLY view of the `orders` table (owned by order-service).
 *
 * The status is mapped as the same three constants the database CHECK
 * constraint allows, so an unknown value fails fast at startup rather
 * than at checkout time.
 */
@Entity
@Table(name = "orders")
@Getter
@Setter
@ToString(of = { "oid", "userid", "status", "totalAmount" })
public class OrderSnapshot {

    public static final String STATUS_CREATED = "CREATED";
    public static final String STATUS_SUCCESS = "SUCCESS";
    public static final String STATUS_FAILED = "FAILED";

    @Id
    @Column(name = "oid")
    private Long oid;

    @Column(name = "userid", nullable = false)
    private Long userid;

    @Enumerated(EnumType.STRING)
    @Column(name = "order_status", nullable = false, length = 20)
    private OrderState status;

    @Column(name = "total_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "razorpay_order_id", length = 100)
    private String razorpayOrderId;

    @Column(name = "razorpay_payment_id", length = 100)
    private String razorpayPaymentId;

    /** Mirrors orders.order_status so the enum can validate the column. */
    public enum OrderState {
        CREATED,
        SUCCESS,
        FAILED
    }
}
