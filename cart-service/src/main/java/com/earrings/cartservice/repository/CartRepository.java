package com.earrings.cartservice.repository;

import com.earrings.cartservice.entity.CartItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CartRepository extends JpaRepository<CartItem, Long> {

    List<CartItem> findByUseridOrderByAddedAtAsc(Long userid);

    /** Matches the UNIQUE(userid, pid) index. */
    Optional<CartItem> findByUseridAndPid(Long userid, Long pid);

    void deleteByUserid(Long userid);

    long countByUserid(Long userid);

    /** Sums quantities rather than counting rows: "12 items", not "3 lines". */
    @org.springframework.data.jpa.repository.Query(
            "select coalesce(sum(c.quantity), 0) from CartItem c where c.userid = :userid")
    int totalQuantityFor(@org.springframework.data.repository.query.Param("userid") Long userid);
}
