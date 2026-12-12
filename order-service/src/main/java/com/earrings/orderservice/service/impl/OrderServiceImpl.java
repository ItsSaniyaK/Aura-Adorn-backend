package com.earrings.orderservice.service.impl;

import com.earrings.orderservice.client.CartServiceClient;
import com.earrings.orderservice.dto.CreateOrderResponse;
import com.earrings.orderservice.dto.OrderResponse;
import com.earrings.orderservice.dto.UpdateOrderStatusRequest;
import com.earrings.orderservice.entity.CartSnapshot;
import com.earrings.orderservice.entity.OrderEntity;
import com.earrings.orderservice.entity.OrderItemEntity;
import com.earrings.orderservice.entity.OrderStatus;
import com.earrings.orderservice.entity.ProductSnapshot;
import com.earrings.orderservice.exception.EmptyCartException;
import com.earrings.orderservice.exception.InvalidOrderStatusException;
import com.earrings.orderservice.exception.OrderAccessDeniedException;
import com.earrings.orderservice.exception.ResourceNotFoundException;
import com.earrings.orderservice.repository.CartSnapshotRepository;
import com.earrings.orderservice.repository.OrderRepository;
import com.earrings.orderservice.repository.ProductSnapshotRepository;
import com.earrings.orderservice.security.AuthenticatedUser;
import com.earrings.orderservice.service.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class OrderServiceImpl implements OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderServiceImpl.class);
    private static final String CURRENCY = "INR";

    /** Admin listings default to a small page and are clamped at the top. */
    private static final int DEFAULT_PAGE_SIZE = 50;
    private static final int MAX_PAGE_SIZE = 200;

    private final OrderRepository orderRepository;
    private final CartSnapshotRepository cartSnapshotRepository;
    private final ProductSnapshotRepository productSnapshotRepository;
    private final CartServiceClient cartServiceClient;

    @Value("${app.order.max-items:50}")
    private int maxItems;

    /**
     * The same shipping rules cart-service uses.
     *
     * These are duplicated rather than fetched over HTTP on purpose: checkout
     * must not depend on cart-service being up, and a cart-service outage
     * should not stop an order being placed. The two MUST be configured with
     * the same values or the customer is quoted one total and charged
     * another -- ORDER_SHIPPING_FLAT and CART_SHIPPING_FLAT are set from the
     * same Render env var for exactly that reason.
     */
    @Value("${app.order.shipping-flat:79.00}")
    private BigDecimal shippingFlat;

    @Value("${app.order.free-shipping-threshold:999.00}")
    private BigDecimal freeShippingThreshold;

    public OrderServiceImpl(OrderRepository orderRepository,
                            CartSnapshotRepository cartSnapshotRepository,
                            ProductSnapshotRepository productSnapshotRepository,
                            CartServiceClient cartServiceClient) {
        this.orderRepository = orderRepository;
        this.cartSnapshotRepository = cartSnapshotRepository;
        this.productSnapshotRepository = productSnapshotRepository;
        this.cartServiceClient = cartServiceClient;
    }

    @Override
    @Transactional
    public CreateOrderResponse createFromCart(Long userid) {
        List<CartSnapshot> lines = cartSnapshotRepository.findByUseridOrderByAddedAtAsc(userid);
        if (lines.isEmpty()) {
            throw new EmptyCartException("Your cart is empty. Add something you love before checking out.");
        }
        if (lines.size() > maxItems) {
            throw new EmptyCartException("Your cart has too many different items. Please split the order.");
        }

        // One lookup for every product in the cart, whatever its size.
        List<Long> pids = lines.stream().map(CartSnapshot::getPid).distinct().toList();
        Map<Long, ProductSnapshot> products = productSnapshotRepository.findByPidIn(pids).stream()
                .collect(Collectors.toMap(ProductSnapshot::getPid, Function.identity()));

        OrderEntity order = new OrderEntity();
        order.setUserid(userid);
        order.setStatus(OrderStatus.CREATED);

        for (CartSnapshot line : lines) {
            ProductSnapshot product = products.get(line.getPid());
            if (product == null) {
                // The product left the catalogue while it sat in the cart.
                throw new ResourceNotFoundException(
                        "One of the items in your cart is no longer available. Please review your cart.");
            }

            OrderItemEntity item = new OrderItemEntity();
            item.setPid(product.getPid());
            item.setPname(product.getPname());
            item.setPprice(product.getPprice());
            item.setQuantity(line.getQuantity());
            order.addItem(item);
        }

        order.recalculateAmounts(shippingFlat, freeShippingThreshold);
        OrderEntity saved = orderRepository.save(order);

        log.info("Order {} created for user {} with {} line(s), subtotal {}, shipping {}, total {}",
                saved.getOid(), userid, lines.size(), saved.getSubtotalAmount(),
                saved.getShippingAmount(), saved.getTotalAmount());

        return new CreateOrderResponse(
                saved.getOid(), saved.getTotalAmount(), CURRENCY,
                saved.getStatus().name(),
                "Order created. Complete the payment to confirm it.");
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderResponse> historyOf(Long userid) {
        return orderRepository.findByUseridOrderByOidDesc(userid).stream()
                .map(OrderResponse::from)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderResponse> allOrders(int limit) {
        return orderRepository.findAllByOrderByOidDesc(PageRequest.of(0, safeLimit(limit))).stream()
                .map(OrderResponse::from)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderResponse> ordersAwaitingDecision(int limit) {
        return orderRepository
                .findByStatusOrderByOidDesc(OrderStatus.CREATED, PageRequest.of(0, safeLimit(limit)))
                .stream()
                .map(OrderResponse::from)
                .toList();
    }

    /**
     * A page size is still a page size. The default is small, and a request
     * for 100000 rows is clamped rather than allowed to pull the whole
     * order book into one response.
     */
    private int safeLimit(int requested) {
        if (requested <= 0) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(requested, MAX_PAGE_SIZE);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse getOne(AuthenticatedUser caller, Long orderId) {
        OrderEntity order = orderRepository.findWithItemsByOid(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("No order found with id " + orderId));

        // Horizontal privilege check: your order, or you are an admin.
        if (!caller.isAdmin() && !order.getUserid().equals(caller.userid())) {
            log.warn("User {} tried to read order {} owned by {}",
                    caller.userid(), orderId, order.getUserid());
            throw new OrderAccessDeniedException("You can only view your own orders.");
        }
        return OrderResponse.from(order);
    }

    @Override
    @Transactional
    public OrderResponse updateStatus(Long orderId, UpdateOrderStatusRequest request) {
        OrderStatus target = OrderStatus.from(request.getStatus());
        if (target == null) {
            throw new InvalidOrderStatusException("Status must be one of CREATED, SUCCESS or FAILED.");
        }

        OrderEntity order = orderRepository.findWithItemsByOid(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("No order found with id " + orderId));

        // A repeated callback (user double-clicks "Pay", or Razorpay retries)
        // must not rewrite a settled order.
        if (order.getStatus() == target) {
            log.info("Order {} is already {}, ignoring the duplicate status update", orderId, target);
            return OrderResponse.from(order);
        }
        if (!order.getStatus().canTransitionTo(target)) {
            throw new InvalidOrderStatusException(
                    "Order " + orderId + " is already " + order.getStatus() + " and cannot become " + target + ".");
        }

        order.setStatus(target);
        if (StringUtils.hasText(request.getRazorpayOrderId())) {
            order.setRazorpayOrderId(request.getRazorpayOrderId());
        }
        if (StringUtils.hasText(request.getRazorpayPaymentId())) {
            order.setRazorpayPaymentId(request.getRazorpayPaymentId());
        }

        OrderEntity saved = orderRepository.save(order);
        log.info("Order {} moved {} -> {}", orderId, "CREATED", target);

        if (target == OrderStatus.SUCCESS) {
            // Only cart-service may delete cart rows, so ask it to.
            // A failure here is logged and ignored by the client.
            cartServiceClient.clearCart(saved.getUserid());
        }
        // On FAILED the cart is deliberately left alone so the customer can
        // simply press "Pay" again.

        return OrderResponse.from(saved);
    }
}
