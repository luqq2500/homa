package com.homa.provider.domain;

import java.util.Objects;

/** One Google or Apple account. It can hold one provider account, and one homeowner account (SETUP-9). */
public record SignInSubject(SignInProvider provider, String subject) {

    public SignInSubject {
        Objects.requireNonNull(provider, "provider");
        Texts.require(subject, "The sign-in subject");
    }

    /** The one string that names this account across contexts, such as {@code GOOGLE:1234}. */
    public String accountKey() {
        return provider.name() + ":" + subject;
    }
}
