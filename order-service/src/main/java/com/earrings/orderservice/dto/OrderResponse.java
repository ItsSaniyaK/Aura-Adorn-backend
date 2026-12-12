package com.earrings.orderservice.dto;

import com.earrings.orderservice.entity.OrderEntity;
import com.earrings.orderservice.entity.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * An order as returned to the customer (or to an admin).
 *
 * Amounts are always the frozen snapshots taken at checkout, never
 * recomputed from the live catalogue.
 */
public class OrderResponse {

    private Long oid;
    private Long userid;
    private OrderStatus status;
    private BigDecimal subtotalAmount;
    private BigDecimal shippingAmount;
    private BigDecimal totalAmount;
    private String razorpayOrderId;
    private String razorpayPaymentId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<OrderItemView> items;
    private int itemCount;

    public OrderResponse(Long oid, Long userid, OrderStatus status,
                         BigDecimal subtotalAmount, BigDecimal shippingAmount, BigDecimal totalAmount,
                         String razorpayOrderId, String razorpayPaymentId,
                         LocalDateTime createdAt, LocalDateTime updatedAt,
                         List<OrderItemView> items) {
        this.oid = oid;
        this.userid = userid;
        this.status = status;
        this.subtotalAmount = subtotalAmount;
        this.shippingAmount = shippingAmount;
        this.totalAmount = totalAmount;
        this.razorpayOrderId = razorpayOrderId;
        this.razorpayPaymentId = razorpayPaymentId;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.items = items;
        this.itemCount = items.stream().mapToInt(OrderItemView::getQuantity).sum();
    }

    public static OrderResponse from(OrderEntity order) {
        List<OrderItemView> items = order.getItems().stream()
                .map(OrderItemView::from)
                .toList();
        return new OrderResponse(
                order.getOid(),
                order.getUserid(),
                order.getStatus(),
                order.getSubtotalAmount(),
                order.getShippingAmount(),
                order.getTotalAmount(),
                order.getRazorpayOrderId(),
                order.getRazorpayPaymentId(),
                order.getCreatedAt(),
                order.getUpdatedAt(),
                items
        );
    }

    public Long getOid() {
        return oid;
    }

    public Long getUserid() {
        return userid;
    }

    public OrderStatus getStatus() {
        return status;
    }

    /** Sum of the line totals. */
    public BigDecimal getSubtotalAmount() {
        return subtotalAmount;
    }

    /** Zero when the order qualified for free shipping. */
    public BigDecimal getShippingAmount() {
        return shippingAmount;
    }

    /** What was charged: subtotal + shipping. */
    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public String getRazorpayOrderId() {
        return razorpayOrderId;
    }

    public String getRazorpayPaymentId() {
        return razorpayPaymentId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public List<OrderItemView> getItems() {
        return items;
    }

    public int getItemCount() {
        return itemCount;
    }
}
