package com.earrings.cartservice.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;

/**
 * Body of PUT /api/cart/{cid}
 *
 * Sends the new absolute quantity, matching what the +/- buttons in the
 * cart page produce. Sending 0 is rejected here -- use DELETE to remove a
 * line, so "empty" can never be confused with "removed".
 */
@Getter
@Setter
public class UpdateCartRequest {

    @Min(value = 1, message = "Quantity must be at least 1")
    @Max(value = 10, message = "You can order at most 10 of a single item")
    private Integer quantity;
}
