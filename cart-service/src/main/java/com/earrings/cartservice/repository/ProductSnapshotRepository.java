package com.earrings.cartservice.repository;

import com.earrings.cartservice.entity.ProductSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProductSnapshotRepository extends JpaRepository<ProductSnapshot, Long> {

    /**
     * A single "WHERE pid IN (...)" query with the images already joined.
     * Fetching the whole cart this way keeps the request at two database
     * round trips regardless of how many lines it has -- the classic fix
     * for N+1 selects.
     */
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = { "images" })
    List<ProductSnapshot> findByPidIn(Collection<Long> pids);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = { "images" })
    Optional<ProductSnapshot> findWithImagesByPid(Long pid);
}
