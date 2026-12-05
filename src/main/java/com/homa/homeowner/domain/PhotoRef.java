package com.homa.homeowner.domain;

/** Where a stored profile photo is kept. */
public record PhotoRef(String key) {

    public PhotoRef {
        Texts.require(key, "The photo key");
    }
}
