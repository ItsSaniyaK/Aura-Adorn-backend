package com.earrings.productservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * Body of POST /api/categories and PUT /api/categories/{id}  (ADMIN only).
 */
@Getter
@Setter
public class CategoryRequest {

    @NotBlank(message = "Category name is required")
    @Size(min = 2, max = 120, message = "Category name must be between 2 and 120 characters")
    private String cname;

    @Size(max = 500, message = "Description must be 500 characters or fewer")
    private String cdescription;
}
