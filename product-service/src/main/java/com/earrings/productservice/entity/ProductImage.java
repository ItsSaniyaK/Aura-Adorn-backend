package com.earrings.productservice.entity;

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

/**
 * Maps to the `product_image` table.
 *
 * Relationship: Product 1 --- * Product_Image
 * The foreign key lives on this (child) side, so this is the owning side
 * of the association.
 */
@Entity
@Table(name = "product_image")
@Getter
@Setter
@ToString(of = { "imgid", "imgurl" })
public class ProductImage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "imgid")
    private Long imgid;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pid", nullable = false)
    private Product product;

    /** Absolute https URL of the photo. */
    @Column(name = "imgurl", nullable = false, length = 500)
    private String imgurl;
}
