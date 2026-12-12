package com.earrings.orderservice.repository;

import com.earrings.orderservice.entity.OrderEntity;
import com.earrings.orderservice.entity.OrderStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OrderRepository extends JpaRepository<OrderEntity, Long> {

    /** Newest first, items loaded in the same round trip. */
    @EntityGraph(attributePaths = { "items" })
    List<OrderEntity> findByUseridOrderByOidDesc(Long userid);

    /**
     * The whole order book, newest first. Only ever called from the
     * ADMIN-only endpoint, and the {@code limit} keeps one page from
     * pulling the entire table into memory.
     */
    @EntityGraph(attributePaths = { "items" })
    List<OrderEntity> findAllByOrderByOidDesc(Pageable pageable);

    /** The subset an administrator still has to act on. */
    @EntityGraph(attributePaths = { "items" })
    List<OrderEntity> findByStatusOrderByOidDesc(OrderStatus status, Pageable pageable);

    @EntityGraph(attributePaths = { "items" })
    Optional<OrderEntity> findWithItemsByOid(Long oid);

    /** Guard against a replayed payment callback moving a settled order. */
    @Query("select count(o) > 0 from OrderEntity o "
            + "where o.oid = :oid and o.userid = :userid and o.status = :status")
    boolean existsByOidAndUseridAndStatus(@Param("oid") Long oid,
                                          @Param("userid") Long userid,
                                          @Param("status") OrderStatus status);
}
