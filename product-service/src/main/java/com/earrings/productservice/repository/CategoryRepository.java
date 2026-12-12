package com.earrings.productservice.repository;

import com.earrings.productservice.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CategoryRepository extends JpaRepository<Category, Long> {

    boolean existsByCnameIgnoreCase(String cname);

    Optional<Category> findByCnameIgnoreCase(String cname);
}
