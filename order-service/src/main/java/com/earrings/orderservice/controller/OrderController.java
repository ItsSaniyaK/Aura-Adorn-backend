package com.earrings.orderservice.controller;

import com.earrings.orderservice.config.InternalServiceToken;
import com.earrings.orderservice.dto.ApiResponse;
import com.earrings.orderservice.dto.CreateOrderResponse;
import com.earrings.orderservice.dto.OrderResponse;
import com.earrings.orderservice.dto.UpdateOrderStatusRequest;
import com.earrings.orderservice.exception.OrderAccessDeniedException;
import com.earrings.orderservice.security.AuthenticatedUser;
import com.earrings.orderservice.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * order-service HTTP API.
 *
 *  POST /api/orders/create          checkout -> order (status CREATED)
 *  GET  /api/orders                 the caller's order history
 *  GET  /api/orders/admin/orders    the whole order book (ADMIN only)
 *  GET  /api/orders/admin/orders/pending  the payment-reconciliation queue
 *  GET  /api/orders/{orderId}       one order, ownership checked
 *  GET  /api/orders/user/{userid}   order history of a user (own id, or ADMIN)
 *  PUT  /api/orders/{orderId}/status  payment-service or ADMIN only
 *
 * A NOTE ON THE TWO "GET BY ID" ROUTES IN THE SPEC
 * -----------------------------------------------
 * The API contract lists both GET /api/orders/{userid} and
 * GET /api/orders/{orderId}. They cannot both be `/{id}` in one Spring
 * controller -- the patterns would be identical. So the by-id route reads
 * an ORDER, and the by-user listing lives at /api/orders/user/{userid}.
 * Both are owner-checked against the JWT.
 */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;
    private final InternalServiceToken internalServiceToken;

    public OrderController(OrderService orderService, InternalServiceToken internalServiceToken) {
        this.orderService = orderService;
        this.internalServiceToken = internalServiceToken;
    }

    @PostMapping("/create")
    public ResponseEntity<ApiResponse<CreateOrderResponse>> create(
            @AuthenticationPrincipal AuthenticatedUser user) {
        CreateOrderResponse created = orderService.createFromCart(user.userid());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(created.getMessage(), created));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<OrderResponse>>> history(
            @AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok(ApiResponse.ok("Order history fetched.", orderService.historyOf(user.userid())));
    }

    /**
     * The whole order book, for the admin console. ADMIN only.
     *
     * Declared before /{orderId} so Spring never tries to match the literal
     * segment "admin" as an order id.
     */
    @GetMapping("/admin/orders")
    public ResponseEntity<ApiResponse<List<OrderResponse>>> allOrders(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(required = false) Integer limit) {
        if (user == null || !user.isAdmin()) {
            throw new OrderAccessDeniedException("Only an administrator can list every order.");
        }
        return ResponseEntity.ok(ApiResponse.ok("Orders fetched.",
                orderService.allOrders(limit == null ? 50 : limit)));
    }

    /** The reconciliation queue: orders still waiting for a payment decision. */
    @GetMapping("/admin/orders/pending")
    public ResponseEntity<ApiResponse<List<OrderResponse>>> pendingOrders(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(required = false) Integer limit) {
        if (user == null || !user.isAdmin()) {
            throw new OrderAccessDeniedException("Only an administrator can list every order.");
        }
        return ResponseEntity.ok(ApiResponse.ok("Pending orders fetched.",
                orderService.ordersAwaitingDecision(limit == null ? 50 : limit)));
    }

    @GetMapping("/user/{userid}")
    public ResponseEntity<ApiResponse<List<OrderResponse>>> historyOfUser(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long userid) {
        if (!user.isAdmin() && !user.userid().equals(userid)) {
            throw new OrderAccessDeniedException("You can only view your own orders.");
        }
        return ResponseEntity.ok(ApiResponse.ok("Order history fetched.", orderService.historyOf(userid)));
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<ApiResponse<OrderResponse>> getOne(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long orderId) {
        return ResponseEntity.ok(ApiResponse.ok("Order fetched.", orderService.getOne(user, orderId)));
    }

    /**
     * The only way an order becomes SUCCESS.
     *
     * Allowed for payment-service (internal token) and for an ADMIN. A
     * signed-in customer calling this gets a 403 -- otherwise anyone could
     * mark their own order paid and receive the earrings for free.
     */
    @PutMapping("/{orderId}/status")
    public ResponseEntity<ApiResponse<OrderResponse>> updateStatus(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long orderId,
            @RequestHeader(name = "X-Internal-Token", required = false) String internalToken,
            @Valid @RequestBody UpdateOrderStatusRequest request) {

        boolean trustedService = internalServiceToken.isValid(internalToken);
        boolean admin = user != null && user.isAdmin();

        if (!trustedService && !admin) {
            throw new OrderAccessDeniedException(
                    "Only the payment service or an administrator can change an order status.");
        }
        return ResponseEntity.ok(ApiResponse.ok("Order status updated.",
                orderService.updateStatus(orderId, request)));
    }
}
