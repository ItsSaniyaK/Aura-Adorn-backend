package com.earrings.orderservice.repository;

import com.earrings.orderservice.entity.CartSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CartSnapshotRepository extends JpaRepository<CartSnapshot, Long> {

    List<CartSnapshot> findByUseridOrderByAddedAtAsc(Long userid);
}
