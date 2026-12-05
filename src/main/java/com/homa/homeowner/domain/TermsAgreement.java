package com.homa.homeowner.domain;

import java.time.Instant;
import java.util.Objects;

/** The version of the Terms of Service a homeowner agreed to, and when (RES-1). */
public record TermsAgreement(String version, Instant agreedAt) {

    public TermsAgreement {
        Texts.require(version, "The Terms of Service version");
        Objects.requireNonNull(agreedAt, "agreedAt");
    }
}
