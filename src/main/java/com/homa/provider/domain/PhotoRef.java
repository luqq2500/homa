package com.homa.provider.domain;

/** Where a face photo is kept in object storage. */
public record PhotoRef(String key) {

    public PhotoRef {
        Texts.require(key, "The photo key");
    }
}
