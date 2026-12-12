package com.earrings.paymentservice.service.impl;

import com.earrings.paymentservice.client.OrderServiceClient;
import com.earrings.paymentservice.client.RazorpayClient;
import com.earrings.paymentservice.dto.CreatePaymentOrderRequest;
import com.earrings.paymentservice.dto.CreateRazorpayOrderResponse;
import com.earrings.paymentservice.dto.VerifyPaymentRequest;
import com.earrings.paymentservice.dto.VerifyPaymentResponse;
import com.earrings.paymentservice.entity.OrderSnapshot;
import com.earrings.paymentservice.entity.Payment;
import com.earrings.paymentservice.entity.RazorpayOrder;
import com.earrings.paymentservice.exception.OrderNotPayableException;
import com.earrings.paymentservice.exception.PaymentAccessDeniedException;
import com.earrings.paymentservice.exception.ResourceNotFoundException;
import com.earrings.paymentservice.repository.OrderSnapshotRepository;
import com.earrings.paymentservice.repository.PaymentRepository;
import com.earrings.paymentservice.service.PaymentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Service
public class PaymentServiceImpl implements PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentServiceImpl.class);

    private final OrderSnapshotRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final RazorpayClient razorpayClient;
    private final OrderServiceClient orderServiceClient;

    @Value("${app.payment.min-amount:1.00}")
    private BigDecimal minAmount;

    @Value("${app.payment.currency:INR}")
    private String currency;

    @Value("${app.razorpay.brand-name:Aura Adorn}")
    private String brandName;

    @Value("${app.payment.receipt-prefix:EAR}")
    private String receiptPrefix;

    public PaymentServiceImpl(OrderSnapshotRepository orderRepository,
                              PaymentRepository paymentRepository,
                              RazorpayClient razorpayClient,
                              OrderServiceClient orderServiceClient) {
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
        this.razorpayClient = razorpayClient;
        this.orderServiceClient = orderServiceClient;
    }

    @Override
    @Transactional
    public CreateRazorpayOrderResponse createRazorpayOrder(Long userid, CreatePaymentOrderRequest request) {
        OrderSnapshot order = orderRepository.findByOidAndUserid(request.getOrderId(), userid)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "We could not find that order on your account."));

        if (order.getStatus() != OrderSnapshot.OrderState.CREATED) {
            throw new OrderNotPayableException("This order has already been paid for.");
        }
        if (order.getTotalAmount() == null
                || order.getTotalAmount().compareTo(minAmount) < 0) {
            throw new OrderNotPayableException("This order cannot be paid for.");
        }

        Map<String, String> notes = new HashMap<>();
        notes.put("order_id", String.valueOf(order.getOid()));
        notes.put("user_id", String.valueOf(userid));
        notes.put("source", "earrings-ecommerce");

        RazorpayOrder razorpayOrder = razorpayClient.createOrder(
                order.getTotalAmount(),
                currency,
                receiptPrefix + "-" + order.getOid() + "-" + System.currentTimeMillis(),
                notes);

        // Remember the link between our order and Razorpay's, so the
        // verification step can find it again.
        Payment payment = paymentRepository.findByRazorpayOrderId(razorpayOrder.getId())
                .orElseGet(Payment::new);
        payment.setOid(order.getOid());
        payment.setUserid(userid);
        payment.setAmount(order.getTotalAmount());
        payment.setCurrency(currency);
        payment.setRazorpayOrderId(razorpayOrder.getId());
        payment.setResult(Payment.RESULT_FAILURE);
        payment.setFailureReason("Awaiting payment");
        paymentRepository.save(payment);

        return razorpayOrder.toCheckoutResponse(razorpayClient.getKeyId(), brandName)
                .withOrderId(order.getOid());
    }

    @Override
    @Transactional
    public VerifyPaymentResponse verify(Long userid, VerifyPaymentRequest request) {
        Payment payment = paymentRepository.findByRazorpayOrderId(request.getRazorpayOrderId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "We have no record of that payment. Please contact support."));

        // The payment must belong to the caller -- otherwise one customer
        // could attach somebody else's successful payment to their order.
        if (!payment.getUserid().equals(userid)) {
            log.warn("User {} tried to verify a payment belonging to {}", userid, payment.getUserid());
            throw new PaymentAccessDeniedException("You can only pay for your own orders.");
        }

        boolean verified = razorpayClient.verifySignature(
                request.getRazorpayOrderId(),
                request.getRazorpayPaymentId(),
                request.getRazorpaySignature());

        payment.setRazorpayPaymentId(request.getRazorpayPaymentId());

        if (verified) {
            payment.setResult(Payment.RESULT_SUCCESS);
            payment.setFailureReason(null);
            log.info("Payment verified for order {} (razorpay {})",
                    payment.getOid(), request.getRazorpayOrderId());
        } else {
            payment.setResult(Payment.RESULT_FAILURE);
            payment.setFailureReason("Signature verification failed");
            log.warn("Payment verification FAILED for order {} (razorpay {}). The order will be marked FAILED.",
                    payment.getOid(), request.getRazorpayOrderId());
        }

        paymentRepository.save(payment);

        // 1 -> SUCCESS, 0 -> FAILED, applied to the order by order-service.
        boolean orderUpdated = orderServiceClient.updateOrderStatus(
                payment.getOid(),
                payment.getResult(),
                payment.getRazorpayOrderId(),
                payment.getRazorpayPaymentId());

        String message = verified
                ? "Payment successful. Thank you for your order."
                : "Payment failed. Please try again.";

        if (!orderUpdated) {
            // Be honest: the money side is settled, the order header is not.
            message = verified
                    ? "Payment successful. Your order is being confirmed, please refresh shortly."
                    : "Payment failed. Please contact support with your order reference.";
            log.error("Order {} was not updated after payment result {}",
                    payment.getOid(), payment.getResult());
        }

        return new VerifyPaymentResponse(
                verified,
                payment.getResult(),
                payment.resultText(),
                payment.getRazorpayOrderId(),
                payment.getRazorpayPaymentId(),
                payment.getOid(),
                payment.getAmount(),
                message);
    }
}
