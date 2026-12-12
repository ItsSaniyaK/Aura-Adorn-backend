package com.earrings.paymentservice.repository;

import com.earrings.paymentservice.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    /** One row per Razorpay order (unique index), so a repeated create is safe. */
    Optional<Payment> findByRazorpayOrderId(String razorpayOrderId);

    Optional<Payment> findByRazorpayPaymentId(String razorpayPaymentId);

    /** The most recent attempt for one of our orders, if there is one. */
    Optional<Payment> findFirstByOidOrderByPayidDesc(Long oid);
}
