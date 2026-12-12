package com.earrings.productservice.dto;

import com.earrings.productservice.entity.Product;

import java.math.BigDecimal;
import java.util.List;

/**
 * A product exactly as the catalogue endpoint returns it.
 *
 * Built from the entity, never the other way round, so the customer and
 * admin screens read exactly the same shape.
 */
public class ProductResponse {

    private Long pid;
    private String pname;
    private BigDecimal pprice;
    private String pdescription;
    private Long categoryId;
    private String categoryName;
    private List<String> images;
    private String primaryImage;

    private ProductResponse(Long pid, String pname, BigDecimal pprice, String pdescription,
                            Long categoryId, String categoryName, List<String> images) {
        this.pid = pid;
        this.pname = pname;
        this.pprice = pprice;
        this.pdescription = pdescription;
        this.categoryId = categoryId;
        this.categoryName = categoryName;
        this.images = images;
        this.primaryImage = images.isEmpty() ? null : images.get(0);
    }

    public static ProductResponse from(Product product) {
        List<String> urls = product.getImages().stream()
                .map(image -> image.getImgurl())
                .toList();
        return new ProductResponse(
                product.getPid(),
                product.getPname(),
                product.getPprice(),
                product.getPdescription(),
                product.getCategory() == null ? null : product.getCategory().getCid(),
                product.getCategory() == null ? null : product.getCategory().getCname(),
                urls
        );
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
}
