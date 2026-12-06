package com.homa.reservation.usecase;

import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.dto.MyReservationsRequest;
import com.homa.reservation.usecase.dto.MyReservationsResponse;
import com.homa.reservation.usecase.port.in.MyReservationsViewer;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

public final class ViewMyReservations implements MyReservationsViewer {

    private final ReservationRepository reservations;
    private final Clock clock;

    public ViewMyReservations(ReservationRepository reservations, Clock clock) {
        this.reservations = reservations;
        this.clock = clock;
    }

    /** Upcoming first, soonest job first; reservations whose job is over follow, most recent first (RES-29). */
    @Override
    public MyReservationsResponse view(MyReservationsRequest request) {
        Instant now = clock.instant();
        List<Reservation> mine = reservations.ofCustomer(request.customerId());
        List<Reservation> upcoming = mine.stream()
                .filter(r -> r.jobTime().end().isAfter(now))
                .sorted(Comparator.comparing((Reservation r) -> r.jobTime().start()))
                .toList();
        List<Reservation> past = mine.stream()
                .filter(r -> !r.jobTime().end().isAfter(now))
                .sorted(Comparator.comparing((Reservation r) -> r.jobTime().start()).reversed())
                .toList();
        return new MyReservationsResponse(java.util.stream.Stream.concat(upcoming.stream(), past.stream())
                .map(r -> new MyReservationsResponse.Item(
                        r.id(), r.checkout().terms().providerId(), r.status().name(), r.jobTime().start(), r.jobTime().end(), r.total()))
                .toList());
    }
}
