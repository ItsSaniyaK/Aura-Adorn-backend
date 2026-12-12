package com.earrings.orderservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Maps to the `order_items` table -- one row per product in the order.
 *
 * Relationship: Order 1 --- * Order_Items
 *
 * pname and pprice are SNAPSHOTS taken at checkout. If the shop raises a
 * price or renames a product tomorrow, last month's order still shows what
 * the customer actually paid.
 */
@Entity
@Table(name = "order_items")
@Getter
@Setter
@ToString(of = { "oiid", "oid", "pid", "pname", "quantity" })
public class OrderItemEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "oiid")
    private Long oiid;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "oid", nullable = false)
    private OrderEntity order;

    @Column(name = "pid", nullable = false)
    private Long pid;

    @Column(name = "pname", nullable = false, length = 200)
    private String pname;

    @Column(name = "pprice", nullable = false, precision = 10, scale = 2)
    private BigDecimal pprice;

    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    /** price x quantity, always rounded to two decimals. */
    public BigDecimal getLineTotal() {
        if (pprice == null || quantity == null) {
            return BigDecimal.ZERO;
        }
        return pprice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
    }
}
