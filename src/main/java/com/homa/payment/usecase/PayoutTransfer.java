package com.homa.payment.usecase;

import com.homa.kernel.Money;
import com.homa.payment.domain.LedgerEntry;
import com.homa.payment.domain.Payout;
import com.homa.payment.domain.PayoutAccount;
import com.homa.payment.usecase.exception.TransferFailed;
import com.homa.payment.usecase.port.out.Ledger;
import com.homa.payment.usecase.port.out.PayoutAccountRepository;
import com.homa.payment.usecase.port.out.PayoutRepository;
import com.homa.payment.usecase.port.out.PayoutTransferer;
import java.time.Instant;
import java.util.Optional;

/**
 * Sends a payout to its provider's verified account when nothing holds it back, and records how that went: sent, or
 * failed once and to be tried again, or failed twice and with Support (PAID-2, PAID-6).
 */
final class PayoutTransfer {

    private final PayoutRepository payouts;
    private final PayoutAccountRepository accounts;
    private final PayoutTransferer transferer;
    private final Ledger ledger;

    PayoutTransfer(
            PayoutRepository payouts, PayoutAccountRepository accounts, PayoutTransferer transferer, Ledger ledger) {
        this.payouts = payouts;
        this.accounts = accounts;
        this.transferer = transferer;
        this.ledger = ledger;
    }

    /** True when the payout was sent now. */
    boolean attempt(Payout payout, Instant now) {
        Optional<PayoutAccount> account = accounts.find(payout.providerId());
        if (account.isEmpty()) {
            return false;
        }
        Optional<Money> amount = payout.amountToSend(now, account.get());
        if (amount.isEmpty()) {
            return false;
        }
        return send(payout, account.get().reference(), amount.get(), now);
    }

    private boolean send(Payout payout, String accountReference, Money amount, Instant now) {
        boolean sent = true;
        try {
            transferer.transfer(payout.reservationId().value(), accountReference, amount);
            payout.sent();
            ledger.append(LedgerEntry.of(LedgerEntry.Kind.PAYOUT_SENT, payout.reservationId(), amount, now));
        } catch (TransferFailed e) {
            payout.transferFailed();
            sent = false;
        }
        payouts.save(payout);
        return sent;
    }
}
