package com.earrings.productservice.service.impl;

import com.earrings.productservice.dto.ProductRequest;
import com.earrings.productservice.dto.ProductResponse;
import com.earrings.productservice.entity.Category;
import com.earrings.productservice.entity.Product;
import com.earrings.productservice.entity.ProductSort;
import com.earrings.productservice.exception.InvalidImageUrlException;
import com.earrings.productservice.exception.ResourceNotFoundException;
import com.earrings.productservice.repository.CategoryRepository;
import com.earrings.productservice.repository.ProductRepository;
import com.earrings.productservice.service.ProductService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.RoundingMode;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Locale;

@Service
public class ProductServiceImpl implements ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductServiceImpl.class);
    private static final int MAX_LIMIT = 100;

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;

    @Value("${app.product.max-images:6}")
    private int maxImages;

    @Value("${app.product.default-image}")
    private String defaultImage;

    public ProductServiceImpl(ProductRepository productRepository,
                              CategoryRepository categoryRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductResponse> list(Long categoryId, String search, ProductSort sort, int limit) {
        Pageable pageable = PageRequest.of(0, clamp(limit), toSpringSort(sort));
        String trimmedSearch = (search == null || search.isBlank()) ? null : search.trim();
        return productRepository.search(categoryId, trimmedSearch, pageable).stream()
                .map(ProductResponse::from)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ProductResponse getById(Long pid) {
        return ProductResponse.from(findOrThrow(pid));
    }

    @Override
    @Transactional
    public ProductResponse create(ProductRequest request) {
        Product product = new Product();
        apply(product, request);
        Product saved = productRepository.save(product);
        log.info("Product {} created: {}", saved.getPid(), saved.getPname());
        return ProductResponse.from(saved);
    }

    @Override
    @Transactional
    public ProductResponse update(Long pid, ProductRequest request) {
        Product product = findOrThrow(pid);
        apply(product, request);
        Product saved = productRepository.save(product);
        log.info("Product {} updated", pid);
        return ProductResponse.from(saved);
    }

    @Override
    @Transactional
    public void delete(Long pid) {
        Product product = findOrThrow(pid);
        // product_image rows go with it thanks to cascade = ALL.
        productRepository.delete(product);
        log.info("Product {} deleted", pid);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductResponse> relatedTo(Long pid, int limit) {
        Product product = findOrThrow(pid);
        return productRepository
                .search(product.getCategory().getCid(), null, PageRequest.of(0, clamp(limit)))
                .stream()
                .filter(candidate -> !candidate.getPid().equals(pid))
                .limit(clamp(limit))
                .map(ProductResponse::from)
                .toList();
    }

    // ------------------------------------------------------------------
    //  helpers
    // ------------------------------------------------------------------

    private void apply(Product product, ProductRequest request) {
        Category category = categoryRepository.findById(request.getPcategoryid())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No category found with id " + request.getPcategoryid()));

        product.setPname(request.getPname().trim());
        product.setPprice(request.getPprice().setScale(2, RoundingMode.HALF_UP));
        product.setPdescription(request.getPdescription() == null
                ? null
                : request.getPdescription().trim());
        product.setCategory(category);

        List<String> urls = sanitiseImages(request.getImages());
        if (!urls.isEmpty()) {
            product.replaceImages(urls);
        } else if (product.getImages().isEmpty() && product.getPid() == null) {
            // A brand new product must have something to show.
            product.replaceImages(List.of(defaultImage));
        }
    }

    /**
     * Validates and de-duplicates the submitted URLs.
     *
     * Restricting the scheme to http/https is what stops a stored
     * `javascript:alert(1)` from ever reaching an <img src> attribute.
     */
    private List<String> sanitiseImages(List<String> images) {
        if (images == null || images.isEmpty()) {
            return List.of();
        }
        if (images.size() > maxImages) {
            throw new InvalidImageUrlException("A product can have at most " + maxImages + " images.");
        }
        return images.stream()
                .filter(url -> url != null && !url.isBlank())
                .map(String::trim)
                .filter(this::isSafeImageUrl)
                .distinct()
                .toList();
    }

    private boolean isSafeImageUrl(String url) {
        if (url == null || url.isBlank()) {
            return false;
        }
        String trimmed = url.trim();
        // Allow root-relative paths like /images/earrings/... for locally served assets
        if (trimmed.startsWith("/") && !trimmed.startsWith("//")) {
            return true;
        }
        try {
            URI uri = new URI(trimmed);
            String scheme = uri.getScheme();
            if (scheme == null) {
                return false;
            }
            String normalised = scheme.toLowerCase(Locale.ROOT);
            return "http".equals(normalised) || "https".equals(normalised);
        } catch (URISyntaxException ex) {
            return false;
        }
    }

    private Product findOrThrow(Long pid) {
        return productRepository.findWithDetailsByPid(pid)
                .orElseThrow(() -> new ResourceNotFoundException("No product found with id " + pid));
    }

    private int clamp(int limit) {
        if (limit <= 0) {
            return 20;
        }
        return Math.min(limit, MAX_LIMIT);
    }

    private Sort toSpringSort(ProductSort sort) {
        ProductSort effective = sort == null ? ProductSort.NEWEST : sort;
        return switch (effective) {
            case PRICE_ASC -> Sort.by(Sort.Direction.ASC, "pprice");
            case PRICE_DESC -> Sort.by(Sort.Direction.DESC, "pprice");
            case NAME_ASC -> Sort.by(Sort.Direction.ASC, "pname");
            case NAME_DESC -> Sort.by(Sort.Direction.DESC, "pname");
            case NEWEST -> Sort.by(Sort.Direction.DESC, "pid");
        };
    }
}
