package com.homa.feedback.usecase.ie;

import com.homa.feedback.domain.CompletedReservation;
import com.homa.feedback.domain.CustomerId;
import com.homa.feedback.domain.ReservationId;
import com.homa.feedback.usecase.port.in.ReservationCompletedIEHandler;
import com.homa.feedback.usecase.port.out.CompletedReservationRepository;
import com.homa.ie.events.ReservationCompletedIE;

/** A job was marked Completed: its two parties can now rate Homa (RATE-1). Told twice, it keeps the first. */
public final class HandleReservationCompletedIE implements ReservationCompletedIEHandler {

    private final CompletedReservationRepository reservations;

    public HandleReservationCompletedIE(CompletedReservationRepository reservations) {
        this.reservations = reservations;
    }

    @Override
    public void handle(ReservationCompletedIE event) {
        ReservationId id = new ReservationId(event.reservationId());
        if (reservations.find(id).isPresent()) {
            return;
        }
        reservations.save(CompletedReservation.completed(
                id,
                new CustomerId(event.customerId()),
                event.customerAccount(),
                event.providerAccount(),
                event.occurredAt()));
    }
}
