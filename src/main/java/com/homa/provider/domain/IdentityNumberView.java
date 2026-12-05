package com.homa.provider.domain;

import java.time.Instant;
import java.util.Objects;

/** One time a Support agent read a person's identity number. */
public record IdentityNumberView(SupportAgent agent, Instant at) {

    public IdentityNumberView {
        Objects.requireNonNull(agent, "agent");
        Objects.requireNonNull(at, "at");
    }
}
