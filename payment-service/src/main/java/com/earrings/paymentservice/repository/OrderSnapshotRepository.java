package com.earrings.paymentservice.repository;

import com.earrings.paymentservice.entity.OrderSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * READ-ONLY view of the `orders` table, which order-service owns.
 *
 * payment-service needs the amount and the customer behind an order id
 * before it will create a Razorpay order. Reading the row here means the
 * amount charged is the amount order-service computed -- the browser's
 * number is never trusted, not even for comparison.
 */
@Repository
public interface OrderSnapshotRepository extends JpaRepository<OrderSnapshot, Long> {

    Optional<OrderSnapshot> findByOidAndUserid(Long oid, Long userid);
}
