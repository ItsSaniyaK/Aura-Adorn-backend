package com.earrings.cartservice.service.impl;

import com.earrings.cartservice.dto.AddToCartRequest;
import com.earrings.cartservice.dto.CartItemView;
import com.earrings.cartservice.dto.CartSummary;
import com.earrings.cartservice.dto.UpdateCartRequest;
import com.earrings.cartservice.entity.CartItem;
import com.earrings.cartservice.entity.CategorySnapshot;
import com.earrings.cartservice.entity.ProductSnapshot;
import com.earrings.cartservice.exception.CartAccessDeniedException;
import com.earrings.cartservice.exception.InvalidQuantityException;
import com.earrings.cartservice.exception.ResourceNotFoundException;
import com.earrings.cartservice.repository.CartRepository;
import com.earrings.cartservice.repository.CategorySnapshotRepository;
import com.earrings.cartservice.repository.ProductSnapshotRepository;
import com.earrings.cartservice.service.CartService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CartServiceImpl implements CartService {

    private static final Logger log = LoggerFactory.getLogger(CartServiceImpl.class);

    private final CartRepository cartRepository;
    private final ProductSnapshotRepository productRepository;
    private final CategorySnapshotRepository categoryRepository;

    @Value("${app.cart.max-quantity-per-item:10}")
    private int maxQuantity;

    @Value("${app.cart.shipping-flat:79.00}")
    private BigDecimal shippingFlat;

    @Value("${app.cart.free-shipping-threshold:999.00}")
    private BigDecimal freeShippingThreshold;

    public CartServiceImpl(CartRepository cartRepository,
                           ProductSnapshotRepository productRepository,
                           CategorySnapshotRepository categoryRepository) {
        this.cartRepository = cartRepository;
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
    }

    @Override
    @Transactional
    public CartSummary add(Long userid, AddToCartRequest request) {
        int requested = request.getQuantity() == null ? 1 : request.getQuantity();
        if (requested < 1) {
            throw new InvalidQuantityException("Quantity must be at least 1.");
        }

        // Reject unknown products before touching the cart.
        ProductSnapshot product = productRepository.findWithImagesByPid(request.getPid())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "That product is no longer available."));

        CartItem line = cartRepository.findByUseridAndPid(userid, product.getPid())
                .orElseGet(() -> {
                    CartItem fresh = new CartItem();
                    fresh.setUserid(userid);
                    fresh.setPid(product.getPid());
                    fresh.setQuantity(0);
                    return fresh;
                });

        int newQuantity = line.getQuantity() + requested;
        if (newQuantity > maxQuantity) {
            throw new InvalidQuantityException(
                    "You can order at most " + maxQuantity + " of a single item.");
        }
        line.setQuantity(newQuantity);

        cartRepository.save(line);
        log.info("User {} added product {} x{}", userid, product.getPid(), requested);
        return buildSummary(userid);
    }

    @Override
    @Transactional(readOnly = true)
    public CartSummary getCart(Long userid) {
        return buildSummary(userid);
    }

    @Override
    @Transactional
    public CartSummary updateQuantity(Long userid, Long cid, UpdateCartRequest request) {
        Integer quantity = request.getQuantity();
        if (quantity == null || quantity < 1) {
            throw new InvalidQuantityException("Quantity must be at least 1.");
        }
        if (quantity > maxQuantity) {
            throw new InvalidQuantityException(
                    "You can order at most " + maxQuantity + " of a single item.");
        }

        CartItem line = findOwnedLine(userid, cid);
        line.setQuantity(quantity);
        cartRepository.save(line);

        return buildSummary(userid);
    }

    @Override
    @Transactional
    public CartSummary removeItem(Long userid, Long cid) {
        CartItem line = findOwnedLine(userid, cid);
        cartRepository.delete(line);
        return buildSummary(userid);
    }

    @Override
    @Transactional
    public CartSummary clear(Long userid) {
        cartRepository.deleteByUserid(userid);
        log.info("Cart cleared for user {}", userid);
        return buildSummary(userid);
    }

    @Override
    @Transactional(readOnly = true)
    public int countItems(Long userid) {
        return cartRepository.totalQuantityFor(userid);
    }

    // ------------------------------------------------------------------
    //  helpers
    // ------------------------------------------------------------------

    /**
     * Loads the cart lines, then the matching products in ONE query, then
     * the categories in ONE query. Three round trips, not three per item.
     */
    private CartSummary buildSummary(Long userid) {
        List<CartItem> lines = cartRepository.findByUseridOrderByAddedAtAsc(userid);
        if (lines.isEmpty()) {
            return new CartSummary(List.of(), shippingFlat, freeShippingThreshold);
        }

        List<Long> productIds = lines.stream().map(CartItem::getPid).distinct().toList();
        Map<Long, ProductSnapshot> products = productRepository.findByPidIn(productIds).stream()
                .collect(Collectors.toMap(ProductSnapshot::getPid, Function.identity()));

        List<Long> categoryIds = products.values().stream()
                .map(ProductSnapshot::getPcategoryid)
                .distinct()
                .toList();
        Map<Long, String> categoryNames = categoryRepository.findByCidIn(categoryIds).stream()
                .collect(Collectors.toMap(CategorySnapshot::getCid, CategorySnapshot::getCname));

        List<CartItemView> views = lines.stream()
                .map(line -> toView(line, products, categoryNames))
                // A product deleted from the catalogue while it sat in a cart
                // is dropped from the view instead of crashing the page.
                .filter(java.util.Objects::nonNull)
                .toList();

        return new CartSummary(views, shippingFlat, freeShippingThreshold);
    }

    private CartItemView toView(CartItem line,
                                Map<Long, ProductSnapshot> products,
                                Map<Long, String> categoryNames) {
        ProductSnapshot product = products.get(line.getPid());
        if (product == null) {
            log.warn("Cart line {} references missing product {}", line.getCid(), line.getPid());
            return null;
        }

        List<String> images = product.getImages().stream()
                .map(image -> image.getImgurl())
                .toList();

        BigDecimal lineTotal = product.getPprice()
                .multiply(BigDecimal.valueOf(line.getQuantity()))
                .setScale(2, java.math.RoundingMode.HALF_UP);

        return new CartItemView(
                line.getCid(),
                product.getPid(),
                product.getPname(),
                product.getPprice(),
                product.getPdescription(),
                product.getPcategoryid(),
                categoryNames.get(product.getPcategoryid()),
                images,
                line.getQuantity(),
                lineTotal
        );
    }

    /**
     * Fetches a line and proves it belongs to the caller.
     *
     * This is the check that makes a horizontal-privilege attack fail:
     * without it, changing the cid in the URL would delete another
     * customer's line.
     */
    private CartItem findOwnedLine(Long userid, Long cid) {
        CartItem line = cartRepository.findById(cid)
                .orElseThrow(() -> new ResourceNotFoundException("That cart item no longer exists."));

        if (!line.getUserid().equals(userid)) {
            log.warn("User {} attempted to modify cart line {} owned by {}",
                    userid, cid, line.getUserid());
            throw new CartAccessDeniedException("You can only change items in your own cart.");
        }
        return line;
    }
}
