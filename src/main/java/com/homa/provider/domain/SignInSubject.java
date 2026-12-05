package com.homa.provider.domain;

import java.util.Objects;

/** One Google or Apple account. It can hold one provider account, and one customer account (SETUP-9). */
public record SignInSubject(SignInProvider provider, String subject) {

    public SignInSubject {
        Objects.requireNonNull(provider, "provider");
        if (subject == null || subject.isBlank()) {
            throw new IllegalArgumentException("The sign-in subject is required");
        }
    }

    /** The one string that names this account across contexts, such as {@code GOOGLE:1234}. */
    public String accountKey() {
        return provider.name() + ":" + subject;
    }
}
