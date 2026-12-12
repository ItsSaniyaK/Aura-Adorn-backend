package com.earrings.productservice.exception;

/**
 * Deleting a category that still holds products -> HTTP 409.
 * The foreign key on product.pcategoryid would otherwise either block the
 * delete or orphan the products, depending on the constraint.
 */
public class CategoryNotEmptyException extends RuntimeException {

    public CategoryNotEmptyException(String message) {
        super(message);
    }
}
