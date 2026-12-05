package com.homa.provider.domain.exception;

/** A rule of the Provider context was broken. The message says which, in the features' language. */
public final class ProviderRuleViolation extends RuntimeException {

    public ProviderRuleViolation(String message) {
        super(message);
    }
}
