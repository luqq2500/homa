package com.homa.provider.domain;

/** Where a face photo is kept in object storage. */
public record PhotoRef(String key) {

    public PhotoRef {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("The photo key is required");
        }
    }
}
