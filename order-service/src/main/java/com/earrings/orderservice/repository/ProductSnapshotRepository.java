package com.earrings.orderservice.repository;

import com.earrings.orderservice.entity.ProductSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface ProductSnapshotRepository extends JpaRepository<ProductSnapshot, Long> {

    /** One query for every product in the cart, whatever the cart size. */
    List<ProductSnapshot> findByPidIn(Collection<Long> pids);
}
