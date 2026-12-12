package com.earrings.productservice.service;

import com.earrings.productservice.dto.ProductRequest;
import com.earrings.productservice.dto.ProductResponse;
import com.earrings.productservice.entity.ProductSort;

import java.util.List;

/**
 * Catalogue read/write rules. Implemented by ProductServiceImpl.
 */
public interface ProductService {

    /**
     * @param categoryId optional filter, null = every category
     * @param search     optional free-text match on name and description
     * @param sort       how the grid should be ordered
     * @param limit      maximum rows, capped at 100
     */
    List<ProductResponse> list(Long categoryId, String search, ProductSort sort, int limit);

    /** @throws ResourceNotFoundException when the id is unknown */
    ProductResponse getById(Long pid);

    /** ADMIN only. Validates the category and every image URL. */
    ProductResponse create(ProductRequest request);

    /** ADMIN only. */
    ProductResponse update(Long pid, ProductRequest request);

    /** ADMIN only. Images are removed by the cascade on the entity. */
    void delete(Long pid);

    /** Used by the "related products" strip on the product page. */
    List<ProductResponse> relatedTo(Long pid, int limit);
}
