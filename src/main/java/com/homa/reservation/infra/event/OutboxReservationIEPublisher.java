package com.homa.reservation.infra.event;

import com.homa.ie.port.ReservationIE;
import com.homa.reservation.usecase.port.out.ReservationIEPublisher;
import com.homa.shared.outbox.OutboxPublisher;

/** The Reservation context's one event publisher: the event goes to the outbox in the transaction that changed the state. */
public final class OutboxReservationIEPublisher implements ReservationIEPublisher {

    private final OutboxPublisher outbox;

    public OutboxReservationIEPublisher(OutboxPublisher outbox) {
        this.outbox = outbox;
    }

    @Override
    public void publish(ReservationIE event) {
        outbox.publish(event);
    }
}
