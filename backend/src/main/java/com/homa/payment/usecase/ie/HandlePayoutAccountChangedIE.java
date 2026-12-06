package com.homa.payment.usecase.ie;

import com.homa.ie.events.PayoutAccountChangedIE;
import com.homa.payment.usecase.port.in.PayoutAccountChangedIEHandler;
import com.homa.payment.usecase.port.out.PayoutAccounts;

public final class HandlePayoutAccountChangedIE implements PayoutAccountChangedIEHandler {

    private final PayoutAccounts accounts;

    public HandlePayoutAccountChangedIE(PayoutAccounts accounts) {
        this.accounts = accounts;
    }

    @Override
    public void handle(PayoutAccountChangedIE event) {
        accounts.save(event.providerId(), event.verified());
    }
}
