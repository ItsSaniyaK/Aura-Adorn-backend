package com.earrings.cartservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

/**
 * READ-ONLY view of the `category` table (owned by product-service).
 * Present so the cart can label each line with its category name.
 */
@Entity
@Table(name = "category")
@Getter
@Setter
@ToString(of = { "cid", "cname" })
public class CategorySnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "cid")
    private Long cid;

    @Column(name = "cname", nullable = false)
    private String cname;
}
