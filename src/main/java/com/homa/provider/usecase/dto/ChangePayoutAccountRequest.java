package com.homa.provider.usecase.dto;

/** The bank account, as a token the payment provider issued to the provider's app. Homa never sees the account. */
public record ChangePayoutAccountRequest(String signInProvider, String signInSubject, String accountToken) {}
