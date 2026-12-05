package com.homa.provider.domain;

import java.util.Objects;

/** Where a provider's payouts go. A new account is Pending until it is verified (SETUP-7). */
public record PayoutAccount(AccountReference reference, boolean verified) {

    public PayoutAccount {
        Objects.requireNonNull(reference, "reference");
    }

    static PayoutAccount pending(AccountReference reference) {
        return new PayoutAccount(reference, false);
    }

    PayoutAccount asVerified() {
        return new PayoutAccount(reference, true);
    }
}
