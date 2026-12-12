package com.earrings.cartservice.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * One line of the cart, already joined with the product it refers to.
 *
 * lineTotal is computed on the server from the CURRENT catalogue price.
 * The browser never sends an amount, so a tampered client cannot change
 * what it will be charged.
 */
public class CartItemView {

    private Long cid;
    private Long pid;
    private String pname;
    private BigDecimal pprice;
    private String pdescription;
    private Long categoryId;
    private String categoryName;
    private List<String> images;
    private String primaryImage;
    private int quantity;
    private BigDecimal lineTotal;

    public CartItemView(Long cid, Long pid, String pname, BigDecimal pprice, String pdescription,
                        Long categoryId, String categoryName, List<String> images,
                        int quantity, BigDecimal lineTotal) {
        this.cid = cid;
        this.pid = pid;
        this.pname = pname;
        this.pprice = pprice;
        this.pdescription = pdescription;
        this.categoryId = categoryId;
        this.categoryName = categoryName;
        this.images = images;
        this.primaryImage = images.isEmpty() ? null : images.get(0);
        this.quantity = quantity;
        this.lineTotal = lineTotal;
    }

    public Long getCid() {
        return cid;
    }

    public Long getPid() {
        return pid;
    }

    public String getPname() {
        return pname;
    }

    public BigDecimal getPprice() {
        return pprice;
    }

    public String getPdescription() {
        return pdescription;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public List<String> getImages() {
        return images;
    }

    public String getPrimaryImage() {
        return primaryImage;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getLineTotal() {
        return lineTotal;
    }
}
