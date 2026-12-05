package com.homa.payment.usecase;

import com.homa.payment.domain.PayoutAccount;
import com.homa.payment.domain.ProviderId;
import com.homa.payment.usecase.port.out.PayoutAccountRepository;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Payout accounts kept in memory. */
final class InMemoryPayoutAccounts implements PayoutAccountRepository {

    private final Map<ProviderId, PayoutAccount> stored = new HashMap<>();

    @Override
    public Optional<PayoutAccount> find(ProviderId providerId) {
        return Optional.ofNullable(stored.get(providerId));
    }

    @Override
    public void save(PayoutAccount account) {
        stored.put(account.providerId(), account);
    }
}
