package com.earrings.productservice.controller;

import com.earrings.productservice.dto.ApiResponse;
import com.earrings.productservice.dto.ProductRequest;
import com.earrings.productservice.dto.ProductResponse;
import com.earrings.productservice.entity.ProductSort;
import com.earrings.productservice.service.ProductService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * product-service HTTP API.
 *
 *  GET    /api/products            public   list + filter + sort
 *  GET    /api/products/{id}       public   single product
 *  GET    /api/products/{id}/related  public  same-category suggestions
 *  POST   /api/products            ADMIN
 *  PUT    /api/products/{id}       ADMIN
 *  DELETE /api/products/{id}       ADMIN
 *
 * The public/ADMIN split is not enforced by annotations here -- it is
 * declared once in config/SecurityConfig, so a new endpoint cannot
 * accidentally skip the check.
 */
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<ProductResponse>>> list(
            @RequestParam(required = false) Long category,
            @RequestParam(required = false) String search,
            @RequestParam(required = false, defaultValue = "newest") String sort,
            @RequestParam(required = false, defaultValue = "60") int limit) {

        List<ProductResponse> products = productService.list(category, search, ProductSort.from(sort), limit);
        return ResponseEntity.ok(ApiResponse.ok("Products fetched.", products));
    }

    @GetMapping("/{pid}")
    public ResponseEntity<ApiResponse<ProductResponse>> getById(@PathVariable Long pid) {
        return ResponseEntity.ok(ApiResponse.ok("Product fetched.", productService.getById(pid)));
    }

    @GetMapping("/{pid}/related")
    public ResponseEntity<ApiResponse<List<ProductResponse>>> related(
            @PathVariable Long pid,
            @RequestParam(required = false, defaultValue = "4") int limit) {
        return ResponseEntity.ok(ApiResponse.ok("Related products fetched.",
                productService.relatedTo(pid, limit)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ProductResponse>> create(@Valid @RequestBody ProductRequest request) {
        ProductResponse created = productService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Product created successfully.", created));
    }

    @PutMapping("/{pid}")
    public ResponseEntity<ApiResponse<ProductResponse>> update(@PathVariable Long pid,
                                                               @Valid @RequestBody ProductRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Product updated successfully.",
                productService.update(pid, request)));
    }

    @DeleteMapping("/{pid}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long pid) {
        productService.delete(pid);
        return ResponseEntity.ok(ApiResponse.ok("Product deleted successfully."));
    }
}
