package com.homa.payment.usecase;

import com.homa.ie.events.PaymentConfirmedIE;
import com.homa.payment.domain.LedgerEntry;
import com.homa.payment.domain.Payment;
import com.homa.payment.domain.Refund;
import com.homa.payment.usecase.dto.PaymentConfirmationRequest;
import com.homa.payment.usecase.dto.PaymentConfirmationResponse;
import com.homa.payment.usecase.exception.PaymentNotFound;
import com.homa.payment.usecase.port.in.PaymentConfirmer;
import com.homa.payment.usecase.port.out.LedgerRepository;
import com.homa.payment.usecase.port.out.PaymentIEPublisher;
import com.homa.payment.usecase.port.out.PaymentNotifier;
import com.homa.payment.usecase.port.out.PaymentRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

public final class ConfirmPayment implements PaymentConfirmer {

    private final PaymentRepository payments;
    private final LedgerRepository ledger;
    private final RefundIssuer refunds;
    private final PaymentNotifier notifier;
    private final PaymentIEPublisher publisher;
    private final Clock clock;

    public ConfirmPayment(
            PaymentRepository payments, LedgerRepository ledger, RefundIssuer refunds, PaymentNotifier notifier, PaymentIEPublisher publisher, Clock clock) {
        this.payments = payments;
        this.ledger = ledger;
        this.refunds = refunds;
        this.notifier = notifier;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Override
    public PaymentConfirmationResponse confirm(PaymentConfirmationRequest request) {
        Payment before = payments.find(request.checkoutId()).orElseThrow(() -> new PaymentNotFound("No payment is due for checkout " + request.checkoutId()));
        Instant now = clock.instant();
        Payment.Confirmation confirmation = before.confirm(request.chargeId(), request.amount(), now);
        payments.save(confirmation.payment());
        if (confirmation.counted()) {
            ledger.append(new LedgerEntry(UUID.randomUUID().toString(), now, LedgerEntry.Kind.PAYMENT_HELD, before.checkoutId(), before.providerId(), request.amount()));
            publisher.publish(new PaymentConfirmedIE(UUID.randomUUID(), now, before.checkoutId(), request.amount()));
        } else {
            Payment.Charge extra = confirmation.payment().charges().get(confirmation.payment().charges().size() - 1);
            refunds.issue(confirmation.payment(), extra, request.amount(), Refund.Reason.PAYMENT_DID_NOT_COUNT);
            notifier.customerToldPaymentRefunded(before.customerId(), before.checkoutId());
        }
        return new PaymentConfirmationResponse(confirmation.counted());
    }
}
