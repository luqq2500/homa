package com.homa.homeowner.domain;

import java.util.UUID;

public record HomeownerId(String value) {

    public HomeownerId {
        Texts.require(value, "The homeowner ID");
    }

    public static HomeownerId generate() {
        return new HomeownerId(UUID.randomUUID().toString());
    }
}
