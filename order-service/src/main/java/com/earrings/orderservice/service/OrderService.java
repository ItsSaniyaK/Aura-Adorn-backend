package com.earrings.orderservice.service;

import com.earrings.orderservice.dto.CreateOrderResponse;
import com.earrings.orderservice.dto.OrderResponse;
import com.earrings.orderservice.dto.UpdateOrderStatusRequest;
import com.earrings.orderservice.security.AuthenticatedUser;

import java.util.List;

/**
 * Order rules.
 */
public interface OrderService {

    /**
     * Checkout: turns the caller's cart into an order with status CREATED.
     *
     * @throws com.earrings.orderservice.exception.EmptyCartException
     *         when the cart holds nothing (400)
     */
    CreateOrderResponse createFromCart(Long userid);

    /** The caller's own order history, newest first. */
    List<OrderResponse> historyOf(Long userid);

    /**
     * The whole order book, newest first. ADMIN only -- the check is in
     * the controller, and the method takes no user id because an admin is
     * not filtering by customer.
     */
    List<OrderResponse> allOrders(int limit);

    /**
     * Orders still waiting for a payment decision (status CREATED).
     * This is the reconciliation queue an administrator works through.
     */
    List<OrderResponse> ordersAwaitingDecision(int limit);

    /**
     * A single order. Ownership is verified against the JWT, so a customer
     * cannot read somebody else's order by changing the id in the URL.
     */
    OrderResponse getOne(AuthenticatedUser caller, Long orderId);

    /**
     * Moves an order to SUCCESS or FAILED.
     *
     * On SUCCESS the cart is emptied through cart-service. On FAILED the
     * cart is left untouched so the customer can try again.
     *
     * A settled order is final: replaying the same callback is a no-op
     * rather than a state change.
     */
    OrderResponse updateStatus(Long orderId, UpdateOrderStatusRequest request);
}
