package com.homa.payment.usecase.ie;

import com.homa.ie.events.ReservationCompletedIE;
import com.homa.payment.domain.Payout;
import com.homa.payment.usecase.port.in.ReservationCompletedIEHandler;
import com.homa.payment.usecase.port.out.PaymentRepository;
import com.homa.payment.usecase.port.out.PayoutRepository;
import java.util.UUID;

public final class HandleReservationCompletedIE implements ReservationCompletedIEHandler {

    private final PaymentRepository payments;
    private final PayoutRepository payouts;

    public HandleReservationCompletedIE(PaymentRepository payments, PayoutRepository payouts) {
        this.payments = payments;
        this.payouts = payouts;
    }

    @Override
    public void handle(ReservationCompletedIE event) {
        payments.find(event.reservationId()).ifPresent(payment -> payouts.save(Payout.waiting(UUID.randomUUID().toString(), event.reservationId(),
                event.providerId(), Payout.Kind.RESERVATION, event.total(), payment.platformFeeBasisPoints(), event.protectionWindowEnd())));
    }
}
