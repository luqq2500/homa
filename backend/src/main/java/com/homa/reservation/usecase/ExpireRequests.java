package com.homa.reservation.usecase;

import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.dto.RequestExpiryRequest;
import com.homa.reservation.usecase.dto.RequestExpiryResponse;
import com.homa.reservation.usecase.port.in.RequestExpirer;
import com.homa.reservation.usecase.port.out.ReservationNotifier;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

public final class ExpireRequests implements RequestExpirer {

    private final ReservationRepository reservations;
    private final ReservationEnder ender;
    private final ReservationNotifier notifier;
    private final Clock clock;

    public ExpireRequests(ReservationRepository reservations, ReservationEnder ender, ReservationNotifier notifier, Clock clock) {
        this.reservations = reservations;
        this.ender = ender;
        this.notifier = notifier;
        this.clock = clock;
    }

    @Override
    public RequestExpiryResponse expireDue(RequestExpiryRequest request) {
        Instant now = clock.instant();
        List<Reservation> due = reservations.requestsDueBy(now);
        for (Reservation reservation : due) {
            Reservation expired = reservation.expire(now);
            ender.ended(expired);
            notifier.customerToldDeclinedOrExpired(expired);
        }
        return new RequestExpiryResponse(due.size());
    }
}
