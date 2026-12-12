package com.earrings.productservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.util.ArrayList;
import java.util.List;

/**
 * Maps to the `category` table.
 *
 * Relationship: Category 1 --- * Product
 *
 * {@code mappedBy} is what makes the "products of this category" side
 * navigable without a second query, while the owning side is
 * Product.pcategory.
 */
@Entity
@Table(name = "category")
@Getter
@Setter
@ToString(of = { "cid", "cname" })
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "cid")
    private Long cid;

    @Column(name = "cname", nullable = false, unique = true, length = 120)
    private String cname;

    @Column(name = "cdescription", length = 500)
    private String cdescription;

    /** Inverse side of the one-to-many. Never saved directly. */
    @OneToMany(mappedBy = "category")
    private List<Product> products = new ArrayList<>();
}
