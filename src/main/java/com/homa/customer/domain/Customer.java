package com.homa.customer.domain;

import java.util.Objects;
import java.util.Optional;

/**
 * A registered customer who makes reservations. A customer exists only once they gave a name, a home address with its
 * city and an arrival note, and agreed to the Terms of Service. A profile photo is optional, and no phone number or ID
 * is asked for (RES-1). A customer is one Google or Apple account, and an account is one customer (RES-2).
 */
public final class Customer {

    private final CustomerId id;
    private final String account;
    private final String name;
    private final HomeAddress address;
    private final PhotoRef photo;
    private final TermsAgreement terms;

    private Customer(
            CustomerId id, String account, String name, HomeAddress address, PhotoRef photo, TermsAgreement terms) {
        this.id = Objects.requireNonNull(id, "id");
        if (account == null || account.isBlank()) {
            throw new IllegalArgumentException("The Google or Apple account is required");
        }
        this.account = account;
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("The name is required");
        }
        this.name = name;
        this.address = Objects.requireNonNull(address, "address");
        this.photo = photo;
        this.terms = Objects.requireNonNull(terms, "terms");
    }

    /** {@code account} names the Google or Apple account that signed in, such as {@code GOOGLE:1234}. */
    public static Customer register(
            CustomerId id, String account, String name, HomeAddress address, PhotoRef photo, TermsAgreement terms) {
        return new Customer(id, account, name, address, photo, terms);
    }

    public CustomerId id() {
        return id;
    }

    public String account() {
        return account;
    }

    public String name() {
        return name;
    }

    public HomeAddress address() {
        return address;
    }

    public Optional<PhotoRef> photo() {
        return Optional.ofNullable(photo);
    }

    public TermsAgreement terms() {
        return terms;
    }
}
