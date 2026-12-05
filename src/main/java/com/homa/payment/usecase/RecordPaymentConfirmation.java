package com.homa.payment.usecase;

import com.homa.ie.events.PaymentConfirmedIE;
import com.homa.payment.domain.CheckoutId;
import com.homa.payment.domain.Confirmation;
import com.homa.payment.domain.Payment;
import com.homa.payment.domain.PaymentReference;
import com.homa.payment.usecase.dto.RecordPaymentConfirmationRequest;
import com.homa.payment.usecase.exception.PaymentNotFound;
import com.homa.payment.usecase.port.in.PaymentConfirmationRecorder;
import com.homa.payment.usecase.port.out.PaymentIEPublisher;
import com.homa.payment.usecase.port.out.PaymentRepository;
import com.homa.payment.usecase.port.out.RefundSender;
import java.time.Clock;
import java.util.UUID;

/**
 * The payment provider says a payment was confirmed. The first confirmed payment of a checkout counts: the money is
 * held and Reservation is told (RES-8, PAID-1). Any later one is for the same checkout paid again, and is refunded in
 * full at once (RES-13). The provider may tell Homa about the same payment more than once, and that changes nothing.
 */
public final class RecordPaymentConfirmation implements PaymentConfirmationRecorder {

    private final PaymentRepository payments;
    private final RefundSender refunds;
    private final PaymentIEPublisher publisher;
    private final Clock clock;

    public RecordPaymentConfirmation(
            PaymentRepository payments, RefundSender refunds, PaymentIEPublisher publisher, Clock clock) {
        this.payments = payments;
        this.refunds = refunds;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Override
    public void record(RecordPaymentConfirmationRequest request) {
        Payment payment = payments.find(new CheckoutId(request.checkoutId()))
                .orElseThrow(() -> new PaymentNotFound("There is no checkout " + request.checkoutId()));
        Confirmation confirmation =
                payment.confirm(new PaymentReference(request.paymentReference()), request.confirmedAt());
        if (confirmation == Confirmation.ALREADY_RECORDED) {
            return;
        }
        payments.save(payment);
        if (confirmation == Confirmation.COUNTED) {
            publisher.publish(new PaymentConfirmedIE(
                    UUID.randomUUID().toString(), clock.instant(), request.checkoutId(), request.confirmedAt()));
        } else {
            refunds.refund(request.paymentReference(), payment.amount());
        }
    }
}
