package com.homa.reservation.usecase;

import com.homa.ie.port.ReservationIE;
import com.homa.reservation.usecase.port.out.ReservationIEPublisher;
import java.util.ArrayList;
import java.util.List;

/** Remembers every event the Reservation context published. */
final class RecordingReservationIEPublisher implements ReservationIEPublisher {

    private final List<ReservationIE> published = new ArrayList<>();

    @Override
    public void publish(ReservationIE event) {
        published.add(event);
    }

    List<ReservationIE> published() {
        return published;
    }

    <T extends ReservationIE> List<T> published(Class<T> type) {
        return published.stream().filter(type::isInstance).map(type::cast).toList();
    }
}
