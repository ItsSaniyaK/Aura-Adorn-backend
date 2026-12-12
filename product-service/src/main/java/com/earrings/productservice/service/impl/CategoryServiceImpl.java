package com.earrings.productservice.service.impl;

import com.earrings.productservice.dto.CategoryRequest;
import com.earrings.productservice.dto.CategoryResponse;
import com.earrings.productservice.entity.Category;
import com.earrings.productservice.exception.CategoryNotEmptyException;
import com.earrings.productservice.exception.DuplicateResourceException;
import com.earrings.productservice.exception.ResourceNotFoundException;
import com.earrings.productservice.repository.CategoryRepository;
import com.earrings.productservice.repository.ProductRepository;
import com.earrings.productservice.service.CategoryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CategoryServiceImpl implements CategoryService {

    private static final Logger log = LoggerFactory.getLogger(CategoryServiceImpl.class);

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    @Value("${app.product.default-image}")
    private String defaultImage;

    public CategoryServiceImpl(CategoryRepository categoryRepository,
                               ProductRepository productRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CategoryResponse> listAll() {
        List<Category> categories = categoryRepository.findAll(Sort.by(Sort.Direction.ASC, "cname"));
        // One count query per category is fine at catalogue size; for a
        // very large catalogue this would become a single GROUP BY.
        return categories.stream()
                .map(category -> CategoryResponse.of(
                        category,
                        productRepository.countByCategory_Cid(category.getCid()),
                        defaultImage))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CategoryResponse getById(Long cid) {
        Category category = findOrThrow(cid);
        return CategoryResponse.of(category,
                productRepository.countByCategory_Cid(cid),
                defaultImage);
    }

    @Override
    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        String name = request.getCname().trim();
        if (categoryRepository.existsByCnameIgnoreCase(name)) {
            throw new DuplicateResourceException("A category named '" + name + "' already exists.");
        }

        Category category = new Category();
        category.setCname(name);
        category.setCdescription(request.getCdescription() == null ? null : request.getCdescription().trim());

        Category saved = categoryRepository.save(category);
        log.info("Category {} created: {}", saved.getCid(), saved.getCname());
        return CategoryResponse.of(saved, 0, defaultImage);
    }

    @Override
    @Transactional
    public CategoryResponse update(Long cid, CategoryRequest request) {
        Category category = findOrThrow(cid);
        String name = request.getCname().trim();

        boolean renamed = !name.equalsIgnoreCase(category.getCname());
        if (renamed && categoryRepository.existsByCnameIgnoreCase(name)) {
            throw new DuplicateResourceException("A category named '" + name + "' already exists.");
        }

        category.setCname(name);
        category.setCdescription(request.getCdescription() == null ? null : request.getCdescription().trim());
        Category saved = categoryRepository.save(category);

        return CategoryResponse.of(saved,
                productRepository.countByCategory_Cid(cid),
                defaultImage);
    }

    @Override
    @Transactional
    public void delete(Long cid) {
        Category category = findOrThrow(cid);
        long productCount = productRepository.countByCategory_Cid(cid);
        if (productCount > 0) {
            throw new CategoryNotEmptyException(
                    "This category still has " + productCount + " product(s). Move or delete them first.");
        }
        categoryRepository.delete(category);
        log.info("Category {} deleted", cid);
    }

    private Category findOrThrow(Long cid) {
        return categoryRepository.findById(cid)
                .orElseThrow(() -> new ResourceNotFoundException("No category found with id " + cid));
    }
}
