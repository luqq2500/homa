package com.homa.customer.domain;

import java.time.Instant;
import java.util.Objects;

/** The version of the Terms of Service a customer agreed to, and when (RES-1). */
public record TermsAgreement(String version, Instant agreedAt) {

    public TermsAgreement {
        if (version == null || version.isBlank()) {
            throw new IllegalArgumentException("The Terms of Service version is required");
        }
        Objects.requireNonNull(agreedAt, "agreedAt");
    }
}
