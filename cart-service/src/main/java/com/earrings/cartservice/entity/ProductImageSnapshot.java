package com.earrings.cartservice.entity;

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

/** READ-ONLY view of the `product_image` table (owned by product-service). */
@Entity
@Table(name = "product_image")
@Getter
@Setter
@ToString(of = { "imgid", "imgurl" })
public class ProductImageSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "imgid")
    private Long imgid;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pid", nullable = false)
    private ProductSnapshot product;

    @Column(name = "imgurl", nullable = false)
    private String imgurl;
}
