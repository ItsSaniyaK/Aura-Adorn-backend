package com.earrings.cartservice.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

/**
 * Body of POST /api/cart/add
 *
 * Note what is NOT here: the user id. The owner is read from the JWT, so a
 * client cannot add a line to somebody else's cart even by editing the
 * request in devtools.
 */
@Getter
@Setter
public class AddToCartRequest {

    @NotNull(message = "Please choose a product")
    private Long pid;

    @NotNull(message = "Please choose a quantity")
    @Min(value = 1, message = "Quantity must be at least 1")
    @Max(value = 10, message = "You can order at most 10 of a single item")
    private Integer quantity = 1;
}
