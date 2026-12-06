package com.homa.payment.usecase;

import com.homa.ie.events.RefundFailedIE;
import com.homa.kernel.Money;
import com.homa.payment.domain.LedgerEntry;
import com.homa.payment.domain.Payment;
import com.homa.payment.domain.Refund;
import com.homa.payment.usecase.exception.RefundRejected;
import com.homa.payment.usecase.port.out.LedgerRepository;
import com.homa.payment.usecase.port.out.PaymentIEPublisher;
import com.homa.payment.usecase.port.out.RefundRepository;
import com.homa.payment.usecase.port.out.RefundSender;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/** Decides a refund and sends it at once, once (CNL-7, CNL-9): if it fails, Support opens a case and handles it by hand. */
public final class RefundIssuer {

    private final RefundRepository refunds;
    private final RefundSender sender;
    private final LedgerRepository ledger;
    private final PaymentIEPublisher publisher;
    private final Clock clock;

    public RefundIssuer(RefundRepository refunds, RefundSender sender, LedgerRepository ledger, PaymentIEPublisher publisher, Clock clock) {
        this.refunds = refunds;
        this.sender = sender;
        this.ledger = ledger;
        this.publisher = publisher;
        this.clock = clock;
    }

    public void issue(Payment payment, Payment.Charge charge, Money amount, Refund.Reason reason) {
        Instant now = clock.instant();
        Refund decided = Refund.decide(UUID.randomUUID().toString(), payment.checkoutId(), charge.chargeId(), amount, reason, now);
        Refund settled;
        try {
            sender.send(charge.chargeId(), amount);
            settled = decided.sent(now);
            ledger.append(new LedgerEntry(UUID.randomUUID().toString(), now, LedgerEntry.Kind.REFUND_SENT, payment.checkoutId(), payment.providerId(), amount));
        } catch (RefundRejected rejected) {
            settled = decided.failed(now);
            publisher.publish(new RefundFailedIE(UUID.randomUUID(), now, decided.id(), payment.checkoutId(), payment.customerId(), amount));
        }
        refunds.save(settled);
    }
}
