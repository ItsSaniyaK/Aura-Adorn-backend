package com.earrings.productservice.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Body of POST /api/products and PUT /api/products/{id}  (ADMIN only).
 *
 * The payload is flat on purpose -- the client sends what it knows and
 * the service layer resolves the Category entity. The same DTO serves
 * create and update, so a partial update means "send the full object".
 */
@Getter
@Setter
public class ProductRequest {

    @NotBlank(message = "Product name is required")
    @Size(min = 2, max = 200, message = "Product name must be between 2 and 200 characters")
    private String pname;

    @NotNull(message = "Price is required")
    @DecimalMin(value = "1.00", message = "Price must be at least 1")
    @DecimalMax(value = "9999999.99", message = "Price is out range")
    private BigDecimal pprice;

    @Size(max = 1000, message = "Description must be 1000 characters or fewer")
    private String pdescription;

    @NotNull(message = "Please choose a category")
    private Long pcategoryid;

    /**
     * One or more image URLs. The first entry becomes the card image.
     * Only http/https is accepted so a `javascript:` URL can never be
     * stored and rendered as an <img src>.
     */
    @Size(max = 6, message = "A product can have at most 6 images")
    private List<String> images = new ArrayList<>();
}
