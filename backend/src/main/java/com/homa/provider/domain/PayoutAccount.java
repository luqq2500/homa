package com.homa.provider.domain;

/** Where a provider is paid. The account's details stay with the payment provider; Homa keeps a reference (PRV-9). */
public record PayoutAccount(String reference, boolean verified) {}
