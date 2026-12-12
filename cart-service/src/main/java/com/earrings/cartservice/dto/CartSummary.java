package com.earrings.cartservice.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * The whole cart plus the totals.
 *
 *   totalItems    sum of quantities        -> the header badge
 *   productCount  number of distinct lines  -> "3 products"
 *   subtotal      sum of line totals
 *   shipping      flat fee, waived above the threshold
 *   grandTotal    what checkout will charge
 *
 * Every figure is derived here on the server from database values.
 */
public class CartSummary {

    private List<CartItemView> items;
    private int totalItems;
    private int productCount;
    private BigDecimal subtotal;
    private BigDecimal shipping;
    private BigDecimal grandTotal;
    private boolean freeShippingApplied;
    private BigDecimal freeShippingThreshold;

    public CartSummary(List<CartItemView> items, BigDecimal shipping,
                       BigDecimal freeShippingThreshold) {
        this.items = items;
        this.productCount = items.size();
        this.totalItems = items.stream().mapToInt(CartItemView::getQuantity).sum();
        this.subtotal = money(items.stream()
                .map(CartItemView::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add));

        // "At or above": the customer sees free shipping the moment the cart
        // reaches the threshold exactly, not a rupee later.
        //
        // The subtotal == 0 case is an EMPTY cart, which must cost nothing at
        // all. Without it an empty cart falls below the threshold and picks
        // up the flat fee, so the cart page would greet a brand-new visitor
        // with a Rs 79 total for the earrings they have not chosen yet.
        boolean cartIsEmpty = items.isEmpty();
        this.freeShippingApplied = cartIsEmpty
                || this.subtotal.compareTo(freeShippingThreshold) >= 0;
        this.shipping = money(this.freeShippingApplied ? BigDecimal.ZERO : shipping);
        this.grandTotal = money(this.subtotal.add(this.shipping));
        this.freeShippingThreshold = freeShippingThreshold;
    }

    /**
     * Two decimal places, half-up.
     *
     * Not cosmetic: order-service recomputes the same figures at checkout
     * and payment-service charges whatever the order says. If the cart
     * printed 1234.5 and the order charged 1234.50 -- or, worse, a
     * differently-rounded figure -- the customer would be charged a number
     * they never saw. Same rounding, same scale, no surprises.
     */
    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    public List<CartItemView> getItems() {
        return items;
    }

    public int getTotalItems() {
        return totalItems;
    }

    public int getProductCount() {
        return productCount;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public BigDecimal getShipping() {
        return shipping;
    }

    public BigDecimal getGrandTotal() {
        return grandTotal;
    }

    public boolean isFreeShippingApplied() {
        return freeShippingApplied;
    }

    public BigDecimal getFreeShippingThreshold() {
        return freeShippingThreshold;
    }
}
