package com.homa.customer.domain;

/** Where a stored profile photo is kept. */
public record PhotoRef(String key) {

    public PhotoRef {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("The photo key is required");
        }
    }
}
