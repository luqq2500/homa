package com.homa.provider.usecase.dto;

/** The new account is verified; the provider is reservable again once it has an active helper (SETUP-2, SETUP-7). */
public record ChangePayoutAccountResponse(String accountReference, boolean reservable) {}
