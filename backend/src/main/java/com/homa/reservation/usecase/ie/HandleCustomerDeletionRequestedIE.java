package com.homa.reservation.usecase.ie;

import com.homa.ie.events.CustomerDeletionRequestedIE;
import com.homa.ie.events.CustomerReservationsClosedIE;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.ReservationEnder;
import com.homa.reservation.usecase.port.in.CustomerDeletionRequestedIEHandler;
import com.homa.reservation.usecase.port.out.ReservationIEPublisher;
import com.homa.reservation.usecase.port.out.ReservationNotifier;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/** A deletion never skips a fee: each open reservation is withdrawn or cancelled under the usual rules first (CUS-7). */
public final class HandleCustomerDeletionRequestedIE implements CustomerDeletionRequestedIEHandler {

    private final ReservationRepository reservations;
    private final ReservationEnder ender;
    private final ReservationNotifier notifier;
    private final ReservationIEPublisher publisher;
    private final Clock clock;

    public HandleCustomerDeletionRequestedIE(
            ReservationRepository reservations, ReservationEnder ender, ReservationNotifier notifier, ReservationIEPublisher publisher, Clock clock) {
        this.reservations = reservations;
        this.ender = ender;
        this.notifier = notifier;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Override
    public void handle(CustomerDeletionRequestedIE event) {
        Instant now = clock.instant();
        for (Reservation open : reservations.openOfCustomer(event.customerId())) {
            if (open.status() == Reservation.Status.REQUESTED) {
                end(open.withdraw(now));
            } else if (now.isBefore(open.jobTime().end())) {
                end(open.cancelByCustomer(now));
            }
        }
        if (reservations.openOfCustomer(event.customerId()).isEmpty()) {
            publisher.publish(new CustomerReservationsClosedIE(UUID.randomUUID(), now, event.customerId()));
        }
    }

    private void end(Reservation ended) {
        ender.ended(ended);
        notifier.providerToldCustomerEnded(ended);
    }
}
