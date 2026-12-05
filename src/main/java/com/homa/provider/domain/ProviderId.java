package com.homa.provider.domain;

import java.util.UUID;

public record ProviderId(String value) {

    public ProviderId {
        Texts.require(value, "The provider ID");
    }

    public static ProviderId generate() {
        return new ProviderId(UUID.randomUUID().toString());
    }
}
