package com.earrings.cartservice.entity;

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

import java.time.LocalDateTime;

/**
 * Maps to the `cart` table -- one row per (user, product) pair.
 *
 * The UNIQUE index uk_cart_userid_pid is what makes "add the same
 * earrings again" behave as an increment rather than a duplicate row.
 *
 * Relationships:
 *   User    1 --- * Cart   (userid, logical -- see UserReference)
 *   Product 1 --- * Cart   (pid,   logical -- see ProductSnapshot)
 */
@Entity
@Table(name = "cart")
@Getter
@Setter
@ToString(of = { "cid", "userid", "pid", "quantity" })
public class CartItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "cid")
    private Long cid;

    @Column(name = "userid", nullable = false)
    private Long userid;

    @Column(name = "pid", nullable = false)
    private Long pid;

    @Column(name = "quantity", nullable = false)
    private Integer quantity = 1;

    @Column(name = "added_at", nullable = false, updatable = false)
    private LocalDateTime addedAt;

    @PrePersist
    void onCreate() {
        if (this.addedAt == null) {
            this.addedAt = LocalDateTime.now();
        }
    }
}
