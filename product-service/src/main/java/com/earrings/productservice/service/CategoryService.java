package com.earrings.productservice.service;

import com.earrings.productservice.dto.CategoryRequest;
import com.earrings.productservice.dto.CategoryResponse;

import java.util.List;

/**
 * Category rules. Implemented by CategoryServiceImpl.
 */
public interface CategoryService {

    List<CategoryResponse> listAll();

    CategoryResponse getById(Long cid);

    /** ADMIN only. Rejects a duplicate name with 409. */
    CategoryResponse create(CategoryRequest request);

    /** ADMIN only. */
    CategoryResponse update(Long cid, CategoryRequest request);

    /**
     * ADMIN only. Refuses with 409 while products still reference the
     * category -- silently deleting them would be worse than an error.
     */
    void delete(Long cid);
}
