package com.earrings.productservice.dto;

import com.earrings.productservice.entity.Category;

import java.util.List;

/**
 * A category plus how many products sit in it, so the frontend can render
 * "Hoop Earrings (4)" without an extra request per category.
 */
public class CategoryResponse {

    private Long cid;
    private String cname;
    private String cdescription;
    private long productCount;
    private String imageUrl;

    public CategoryResponse(Long cid, String cname, String cdescription,
                            long productCount, String imageUrl) {
        this.cid = cid;
        this.cname = cname;
        this.cdescription = cdescription;
        this.productCount = productCount;
        this.imageUrl = imageUrl;
    }

    public static CategoryResponse of(Category category, long productCount, String imageUrl) {
        return new CategoryResponse(
                category.getCid(),
                category.getCname(),
                category.getCdescription(),
                productCount,
                imageUrl
        );
    }

    public static List<CategoryResponse> of(List<Category> categories, String imageUrl) {
        return categories.stream().map(c -> of(c, c.getProducts().size(), imageUrl)).toList();
    }

    public Long getCid() {
        return cid;
    }

    public String getCname() {
        return cname;
    }

    public String getCdescription() {
        return cdescription;
    }

    public long getProductCount() {
        return productCount;
    }

    public String getImageUrl() {
        return imageUrl;
    }
}
