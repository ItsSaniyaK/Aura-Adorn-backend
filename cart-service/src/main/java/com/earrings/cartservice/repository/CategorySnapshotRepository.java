package com.earrings.cartservice.repository;

import com.earrings.cartservice.entity.CategorySnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Read-only access to `category`. Used to label cart lines.
 */
@Repository
public interface CategorySnapshotRepository extends JpaRepository<CategorySnapshot, Long> {

    List<CategorySnapshot> findByCidIn(List<Long> ids);
}
