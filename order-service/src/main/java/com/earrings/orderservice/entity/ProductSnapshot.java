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

import java.math.BigDecimal;

/**
 * READ-ONLY view of the `product` table, owned by product-service.
 * Used to snapshot the name and price onto each order line.
 */
@Entity
@Table(name = "product")
@Getter
@Setter
@ToString(of = { "pid", "pname", "pprice" })
public class ProductSnapshot {

    @Id
    @Column(name = "pid")
    private Long pid;

    @Column(name = "pname", nullable = false, length = 200)
    private String pname;

    @Column(name = "pprice", nullable = false, precision = 10, scale = 2)
    private BigDecimal pprice;
}
