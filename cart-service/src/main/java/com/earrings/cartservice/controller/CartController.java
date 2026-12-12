package com.earrings.cartservice.controller;

import com.earrings.cartservice.config.InternalServiceToken;
import com.earrings.cartservice.dto.AddToCartRequest;
import com.earrings.cartservice.dto.ApiResponse;
import com.earrings.cartservice.dto.CartSummary;
import com.earrings.cartservice.dto.UpdateCartRequest;
import com.earrings.cartservice.exception.CartAccessDeniedException;
import com.earrings.cartservice.security.AuthenticatedUser;
import com.earrings.cartservice.service.CartService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * cart-service HTTP API.
 *
 *  POST   /api/cart/add            add a product (increments if present)
 *  GET    /api/cart                the signed-in customer's cart
 *  GET    /api/cart/count          badge number for the header
 *  GET    /api/cart/{userid}       admin view; a customer may only ask for their own id
 *  PUT    /api/cart/{cid}          set a new quantity
 *  DELETE /api/cart/{cid}          remove one line
 *  DELETE /api/cart/clear/{userid} empty the cart
 *  DELETE /api/cart/clear          empty the signed-in customer's cart
 *
 * WHERE THE USER ID COMES FROM
 * ---------------------------
 * Always from the JWT cookie, never from the request. `{userid}` is only
 * honoured when it equals the caller's own id, or when the caller is an
 * ADMIN. Anything else is a 403. order-service also calls the internal
 * clear endpoint with X-Internal-Token after a successful payment.
 */
@RestController
@RequestMapping("/api/cart")
public class CartController {

    private final CartService cartService;
    private final InternalServiceToken internalServiceToken;

    public CartController(CartService cartService, InternalServiceToken internalServiceToken) {
        this.cartService = cartService;
        this.internalServiceToken = internalServiceToken;
    }

    @PostMapping("/add")
    public ResponseEntity<ApiResponse<CartSummary>> add(@AuthenticationPrincipal AuthenticatedUser user,
                                                        @Valid @RequestBody AddToCartRequest request) {
        CartSummary cart = cartService.add(user.userid(), request);
        return ResponseEntity.ok(ApiResponse.ok("Added to your cart.", cart));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<CartSummary>> myCart(@AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok(ApiResponse.ok("Cart fetched.", cartService.getCart(user.userid())));
    }

    @GetMapping("/count")
    public ResponseEntity<ApiResponse<Integer>> count(@AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok(ApiResponse.ok("Cart count fetched.", cartService.countItems(user.userid())));
    }

    /**
     * Kept because the API contract lists it, but the id is verified against
     * the JWT before anything is returned.
     */
    @GetMapping("/{userid}")
    public ResponseEntity<ApiResponse<CartSummary>> cartOf(@AuthenticationPrincipal AuthenticatedUser user,
                                                           @PathVariable Long userid) {
        assertMayAccess(user, userid);
        return ResponseEntity.ok(ApiResponse.ok("Cart fetched.", cartService.getCart(userid)));
    }

    @PutMapping("/{cid}")
    public ResponseEntity<ApiResponse<CartSummary>> update(@AuthenticationPrincipal AuthenticatedUser user,
                                                           @PathVariable Long cid,
                                                           @Valid @RequestBody UpdateCartRequest request) {
        CartSummary cart = cartService.updateQuantity(user.userid(), cid, request);
        return ResponseEntity.ok(ApiResponse.ok("Cart updated.", cart));
    }

    @DeleteMapping("/{cid}")
    public ResponseEntity<ApiResponse<CartSummary>> remove(@AuthenticationPrincipal AuthenticatedUser user,
                                                           @PathVariable Long cid) {
        return ResponseEntity.ok(ApiResponse.ok("Item removed from your cart.",
                cartService.removeItem(user.userid(), cid)));
    }

    @DeleteMapping("/clear/{userid}")
    public ResponseEntity<ApiResponse<CartSummary>> clearForUser(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long userid,
            @RequestHeader(name = "X-Internal-Token", required = false) String internalToken) {
        // order-service clears the cart after payment, and it cannot present
        // the customer's JWT, so it authenticates with the internal token.
        // Otherwise the same "your cart only" rule applies as everywhere else.
        Long target = internalServiceToken.isValid(internalToken)
                ? userid
                : resolveOwn(user, userid);
        return ResponseEntity.ok(ApiResponse.ok("Cart cleared.", cartService.clear(target)));
    }

    @DeleteMapping("/clear")
    public ResponseEntity<ApiResponse<CartSummary>> clearMine(@AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok(ApiResponse.ok("Cart cleared.", cartService.clear(user.userid())));
    }

    // ------------------------------------------------------------------

    private Long resolveOwn(AuthenticatedUser user, Long userid) {
        if (user.isAdmin() || user.userid().equals(userid)) {
            return userid;
        }
        throw new CartAccessDeniedException("You can only access your own cart.");
    }

    private void assertMayAccess(AuthenticatedUser user, Long userid) {
        resolveOwn(user, userid);
    }
}
