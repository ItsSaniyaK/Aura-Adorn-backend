package com.earrings.orderservice.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Maps to the `orders` table.
 *
 * The physical table is `orders` because `order` is reserved in MySQL 8;
 * the column that the spec calls `Status` is `order_status` for the same
 * reason, and is exposed to clients as "status".
 *
 * Relationship: Order 1 --- * Order_Items (owned here, cascade delete).
 * The userid column points at users(userid), the table user-service owns.
 */
@Entity
@Table(name = "orders")
@Getter
@Setter
@ToString(of = { "oid", "userid", "status", "totalAmount" })
public class OrderEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "oid")
    private Long oid;

    @Column(name = "userid", nullable = false)
    private Long userid;

    @Enumerated(EnumType.STRING)
    @Column(name = "order_status", nullable = false, length = 20)
    private OrderStatus status = OrderStatus.CREATED;

    /**
     * Sum of the item line totals, frozen at checkout.
     *
     * A later price change must not rewrite what someone was charged, so
     * this is a stored snapshot and not a join back to the catalogue.
     */
    @Column(name = "subtotal_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal subtotalAmount = BigDecimal.ZERO;

    /**
     * What delivery cost for this order, frozen at checkout.
     *
     * Stored rather than recalculated because the free-shipping threshold
     * may change later; an order placed when shipping was free must keep
     * showing zero.
     */
    @Column(name = "shipping_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal shippingAmount = BigDecimal.ZERO;

    /**
     * The single amount that is charged: subtotal + shipping.
     *
     * This is the value payment-service converts to paise, so it has to be
     * exactly the figure the customer was shown in the cart.
     */
    @Column(name = "total_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Column(name = "razorpay_order_id", length = 100)
    private String razorpayOrderId;

    @Column(name = "razorpay_payment_id", length = 100)
    private String razorpayPaymentId;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<OrderItemEntity> items = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    /** Adds a line and fixes the child's back-reference, which JPA needs
     *  before the insert will include it. */
    public void addItem(OrderItemEntity item) {
        item.setOrder(this);
        this.items.add(item);
    }

    /**
     * Recomputes the money columns from the lines and the shipping rules.
     *
     * The three values are written together because the database has a CHECK
     * constraint that total = subtotal + shipping; setting them piecemeal
     * would violate it.
     *
     * @param flatShipping      what delivery costs below the threshold
     * @param freeShippingAbove subtotal at or above which delivery is free
     */
    public void recalculateAmounts(BigDecimal flatShipping, BigDecimal freeShippingAbove) {
        BigDecimal subtotal = this.items.stream()
                .map(OrderItemEntity::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // "at or above" is inclusive, so the customer sees the free-shipping
        // message the moment the cart hits the threshold exactly.
        boolean freeShipping = subtotal.compareTo(freeShippingAbove) >= 0;

        BigDecimal shipping = freeShipping ? BigDecimal.ZERO : flatShipping;

        this.subtotalAmount = money(subtotal);
        this.shippingAmount = money(shipping);
        this.totalAmount = money(this.subtotalAmount.add(this.shippingAmount));
    }

    /** Two decimal places, half-up -- the scale the columns are declared at. */
    private BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
