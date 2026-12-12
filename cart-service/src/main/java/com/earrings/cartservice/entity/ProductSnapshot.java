package com.earrings.cartservice.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * A READ-ONLY view of the `product` table, which product-service owns.
 *
 * WHY A SECOND ENTITY FOR THE SAME TABLE?
 * ---------------------------------------
 * All six services point at the same MySQL schema, so cart-service has to
 * answer "what is this product called and what does it cost?" when it
 * renders the cart. Doing that with one extra HTTP hop per cart line
 * would be slower and far less reliable (one flaky product-service would
 * take the cart down with it), so the catalogue tables are mapped here for
 * SELECT only.
 *
 * The division of responsibility still holds:
 *   product-service  -> creates, updates and deletes catalogue rows
 *   cart-service     -> only ever reads them, never writes
 * There is no save() call for this class anywhere in cart-service.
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

    @Column(name = "pname", nullable = false)
    private String pname;

    @Column(name = "pprice", nullable = false, precision = 10, scale = 2)
    private BigDecimal pprice;

    @Column(name = "pdescription", length = 1000)
    private String pdescription;

    @Column(name = "pcategoryid", nullable = false)
    private Long pcategoryid;

    @OneToMany(mappedBy = "product", fetch = FetchType.EAGER, cascade = CascadeType.ALL)
    private List<ProductImageSnapshot> images = new ArrayList<>();

    /** First photo, used on the cart row. */
    public String primaryImage() {
        return images.isEmpty() ? null : images.get(0).getImgurl();
    }
}
