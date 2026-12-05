package com.homa.payment.usecase.ie;

import com.homa.ie.events.PayoutAccountChangedIE;
import com.homa.payment.domain.PayoutAccount;
import com.homa.payment.domain.ProviderId;
import com.homa.payment.usecase.port.in.PayoutAccountChangedIEHandler;
import com.homa.payment.usecase.port.out.PayoutAccountRepository;

/**
 * Keeps the payout account the Provider context last announced. An announcement older than the one in use is ignored,
 * so a late delivery cannot bring an old account back. Payouts wait until the account is verified (SETUP-7).
 */
public final class HandlePayoutAccountChangedIE implements PayoutAccountChangedIEHandler {

    private final PayoutAccountRepository accounts;

    public HandlePayoutAccountChangedIE(PayoutAccountRepository accounts) {
        this.accounts = accounts;
    }

    @Override
    public void handle(PayoutAccountChangedIE event) {
        ProviderId provider = new ProviderId(event.providerId());
        boolean newer = accounts.find(provider).map(known -> !known.asOf().isAfter(event.occurredAt())).orElse(true);
        if (newer) {
            accounts.save(new PayoutAccount(provider, event.accountReference(), event.verified(), event.occurredAt()));
        }
    }
}
