package com.homa.provider.domain;

/** A member of Homa's Support team. */
public record SupportAgent(String id) {

    public SupportAgent {
        Texts.require(id, "The Support agent ID");
    }
}
