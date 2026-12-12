package com.earrings.cartservice.service;

import com.earrings.cartservice.dto.AddToCartRequest;
import com.earrings.cartservice.dto.CartSummary;
import com.earrings.cartservice.dto.UpdateCartRequest;

/**
 * Cart rules. Every method takes the OWNING user id, and that id always
 * comes from the verified JWT -- see CartController.
 */
public interface CartService {

    /**
     * Adds a product, or increments the quantity when it is already there.
     * Refuses quantities above app.cart.max-quantity-per-item with 400.
     */
    CartSummary add(Long userid, AddToCartRequest request);

    /** Full cart with totals. An empty cart is a valid, happy result. */
    CartSummary getCart(Long userid);

    /**
     * Sets a new absolute quantity for one line.
     *
     * @throws com.earrings.cartservice.exception.CartAccessDeniedException
     *         when the line belongs to a different customer (403)
     * @throws com.earrings.cartservice.exception.ResourceNotFoundException
     *         when the line does not exist (404)
     */
    CartSummary updateQuantity(Long userid, Long cid, UpdateCartRequest request);

    /** Removes one line. */
    CartSummary removeItem(Long userid, Long cid);

    /** Empties the cart. Called after a successful payment. */
    CartSummary clear(Long userid);

    /** Just the badge number, for the header. */
    int countItems(Long userid);
}
