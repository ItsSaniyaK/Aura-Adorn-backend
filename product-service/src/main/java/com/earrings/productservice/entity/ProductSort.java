package com.earrings.productservice.entity;

/**
 * The orderings the storefront is allowed to ask for.
 *
 * Keeping them in an enum means a hostile `sort` query parameter can only
 * ever pick one of these; the service then maps it to a fixed
 * {@code Sort} object. Building the sort from raw request text would open
 * the door to sorting by columns the client has no business seeing.
 */
public enum ProductSort {

    NEWEST("newest"),
    PRICE_ASC("priceAsc"),
    PRICE_DESC("priceDesc"),
    NAME_ASC("nameAsc"),
    NAME_DESC("nameDesc");

    private final String key;

    ProductSort(String key) {
        this.key = key;
    }

    public String getKey() {
        return key;
    }

    /** Resolves "?sort=priceAsc"; anything unrecognised falls back to NEWEST. */
    public static ProductSort from(String raw) {
        if (raw == null || raw.isBlank()) {
            return NEWEST;
        }
        for (ProductSort value : values()) {
            if (value.key.equalsIgnoreCase(raw.trim()) || value.name().equalsIgnoreCase(raw.trim())) {
                return value;
            }
        }
        return NEWEST;
    }
}
