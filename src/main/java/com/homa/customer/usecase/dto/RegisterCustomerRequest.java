package com.homa.customer.usecase.dto;

/**
 * A customer registers (RES-1). {@code account} is the Google or Apple account that signed in. The photo is optional.
 * {@code agreedTermsVersion} is the version of the Terms of Service the customer agreed to.
 */
public record RegisterCustomerRequest(
        String account,
        String name,
        String address,
        String city,
        String arrivalNote,
        String photoKey,
        String agreedTermsVersion) {}
