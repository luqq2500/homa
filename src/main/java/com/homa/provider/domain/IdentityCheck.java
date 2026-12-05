package com.homa.provider.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

/**
 * What the identity verification service confirmed about a person: the facts only. Homa decides what they mean
 * ({@link Person#verify}). Copies of the documents and the face-scan data stay with the service (SETUP-5). A check that
 * did not pass has no facts, so only a passed check is held to having all of them.
 */
public record IdentityCheck(
        boolean passed,
        String name,
        IdentityNumber number,
        LocalDate dateOfBirth,
        Residency residency,
        PhotoRef facePhoto,
        boolean agreedToPrivacyNotice,
        Instant checkedAt) {

    public IdentityCheck {
        if (passed) {
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException("The name is required");
            }
            Objects.requireNonNull(number, "number");
            Objects.requireNonNull(dateOfBirth, "dateOfBirth");
            Objects.requireNonNull(residency, "residency");
            Objects.requireNonNull(facePhoto, "facePhoto");
            Objects.requireNonNull(checkedAt, "checkedAt");
        }
    }

    /** The service reports that the person did not pass. */
    public static IdentityCheck notPassed() {
        return new IdentityCheck(false, null, null, null, null, null, false, null);
    }
}
