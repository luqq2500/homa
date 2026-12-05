package com.homa.homeowner.domain;

import java.util.Objects;
import java.util.Optional;

/**
 * A registered customer who makes reservations. A homeowner exists only once they gave a name, a home address with its
 * city and an arrival note, and agreed to the Terms of Service. A profile photo is optional, and no phone number or ID
 * is asked for (RES-1). A homeowner is one Google or Apple account, and an account is one homeowner (RES-2).
 */
public final class Homeowner {

    private final HomeownerId id;
    private final String account;
    private final String name;
    private final HomeAddress address;
    private final PhotoRef photo;
    private final TermsAgreement terms;

    private Homeowner(
            HomeownerId id, String account, String name, HomeAddress address, PhotoRef photo, TermsAgreement terms) {
        this.id = Objects.requireNonNull(id, "id");
        Texts.require(account, "The Google or Apple account");
        this.account = account;
        Texts.require(name, "The name");
        this.name = name;
        this.address = Objects.requireNonNull(address, "address");
        this.photo = photo;
        this.terms = Objects.requireNonNull(terms, "terms");
    }

    /** {@code account} names the Google or Apple account that signed in, such as {@code GOOGLE:1234}. */
    public static Homeowner register(
            HomeownerId id, String account, String name, HomeAddress address, PhotoRef photo, TermsAgreement terms) {
        return new Homeowner(id, account, name, address, photo, terms);
    }

    public HomeownerId id() {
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
