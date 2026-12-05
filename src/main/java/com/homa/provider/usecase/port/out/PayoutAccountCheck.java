package com.homa.provider.usecase.port.out;

import com.homa.provider.domain.AccountReference;

/** What the payment provider confirmed about a bank account: its reference, and whether the provider holds it. */
public record PayoutAccountCheck(AccountReference reference, boolean heldByProvider) {}
