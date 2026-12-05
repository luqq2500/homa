package com.homa.provider.domain;

/** The payment provider's reference to a bank account. Homa never holds the account details. */
public record AccountReference(String value) {

    public AccountReference {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("The account reference is required");
        }
    }
}
