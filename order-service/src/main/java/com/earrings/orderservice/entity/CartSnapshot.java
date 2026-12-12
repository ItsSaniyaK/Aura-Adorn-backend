package com.earrings.orderservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * READ-ONLY view of the `cart` table, which cart-service owns.
 *
 * order-service needs the cart contents at the moment of checkout. Reading
 * the row directly inside the checkout transaction means the order and the
 * cart are guaranteed to be consistent with each other -- if cart-service
 * were called over HTTP instead, the cart could change between the two
 * calls and the customer could be charged for something they had removed.
 *
 * No INSERT/UPDATE is ever issued against this class.
 */
@Entity
@Table(name = "cart")
@Getter
@Setter
@ToString(of = { "cid", "userid", "pid", "quantity" })
public class CartSnapshot {

    @Id
    @Column(name = "cid")
    private Long cid;

    @Column(name = "userid", nullable = false)
    private Long userid;

    @Column(name = "pid", nullable = false)
    private Long pid;

    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    @Column(name = "added_at")
    private LocalDateTime addedAt;
}
