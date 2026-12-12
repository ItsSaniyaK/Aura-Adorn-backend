package com.earrings.productservice.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Maps to the `product` table.
 *
 * Relationships owned by this entity:
 *   ManyToOne  -> Category       (many products share one category)
 *   OneToMany  -> ProductImage   (a product has several photos)
 *
 * cascade = ALL on the images means deleting a product takes its photos
 * with it; orphanRemoval lets a single image be dropped by removing it
 * from the list.
 */
@Entity
@Table(name = "product")
@Getter
@Setter
@ToString(of = { "pid", "pname", "pprice" })
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "pid")
    private Long pid;

    @Column(name = "pname", nullable = false, length = 200)
    private String pname;

    /** DECIMAL(10,2) in MySQL, mapped to BigDecimal to keep money exact. */
    @Column(name = "pprice", nullable = false, precision = 10, scale = 2)
    private BigDecimal pprice;

    @Column(name = "pdescription", length = 1000)
    private String pdescription;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "pcategoryid", nullable = false)
    private Category category;

    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ProductImage> images = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }

    /**
     * Replaces the image list and fixes the back-reference on each child.
     * JPA needs both halves of the association to be consistent, otherwise
     * a new image would never be inserted.
     */
    public void replaceImages(List<String> imageUrls) {
        this.images.clear();
        if (imageUrls == null) {
            return;
        }
        for (String url : imageUrls) {
            if (url == null || url.isBlank()) {
                continue;
            }
            ProductImage image = new ProductImage();
            image.setImgurl(url.trim());
            image.setProduct(this);
            this.images.add(image);
        }
    }

    /** The photo shown on the product card, or null when there are none. */
    public String primaryImageUrl() {
        return images.isEmpty() ? null : images.get(0).getImgurl();
    }
}
