package com.earrings.productservice.repository;

import com.earrings.productservice.entity.Product;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {

    /**
     * Loads products together with their category and images.
     *
     * The two @EntityGraph attributes are what stop the "N+1 query"
     * problem: without them Hibernate would run one extra SELECT per
     * product for its category and one more per image, which turns a
     * 12-row catalogue page into ~40 queries.
     */
    @EntityGraph(attributePaths = { "category", "images" })
    @Query("""
            SELECT DISTINCT p FROM Product p
            LEFT JOIN p.category c
            WHERE (:categoryId IS NULL OR c.cid = :categoryId)
              AND (:search IS NULL
                   OR LOWER(p.pname) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(p.pdescription) LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    List<Product> search(@Param("categoryId") Long categoryId,
                         @Param("search") String search,
                         Pageable pageable);

    @EntityGraph(attributePaths = { "category", "images" })
    Optional<Product> findWithDetailsByPid(Long pid);

    /** Used to block deleting a category that still has products. */
    long countByCategory_Cid(Long categoryId);
}
