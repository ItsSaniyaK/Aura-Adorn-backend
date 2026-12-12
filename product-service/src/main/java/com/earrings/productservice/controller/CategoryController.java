package com.earrings.productservice.controller;

import com.earrings.productservice.dto.ApiResponse;
import com.earrings.productservice.dto.CategoryRequest;
import com.earrings.productservice.dto.CategoryResponse;
import com.earrings.productservice.service.CategoryService;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * category-service HTTP API.
 *
 *  GET    /api/categories          public
 *  GET    /api/categories/{id}     public
 *  POST   /api/categories          ADMIN
 *  PUT    /api/categories/{id}     ADMIN
 *  DELETE /api/categories/{id}     ADMIN
 */
@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<CategoryResponse>>> list() {
        return ResponseEntity.ok(ApiResponse.ok("Categories fetched.", categoryService.listAll()));
    }

    @GetMapping("/{cid}")
    public ResponseEntity<ApiResponse<CategoryResponse>> getById(@PathVariable Long cid) {
        return ResponseEntity.ok(ApiResponse.ok("Category fetched.", categoryService.getById(cid)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<CategoryResponse>> create(@Valid @RequestBody CategoryRequest request) {
        CategoryResponse created = categoryService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Category created successfully.", created));
    }

    @PutMapping("/{cid}")
    public ResponseEntity<ApiResponse<CategoryResponse>> update(@PathVariable Long cid,
                                                                 @Valid @RequestBody CategoryRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Category updated successfully.",
                categoryService.update(cid, request)));
    }

    @DeleteMapping("/{cid}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long cid) {
        categoryService.delete(cid);
        return ResponseEntity.ok(ApiResponse.ok("Category deleted successfully."));
    }
}
