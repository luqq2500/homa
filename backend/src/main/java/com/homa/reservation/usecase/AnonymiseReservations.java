package com.homa.reservation.usecase;

import com.homa.kernel.MalaysiaTime;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.dto.ReservationAnonymisationRequest;
import com.homa.reservation.usecase.dto.ReservationAnonymisationResponse;
import com.homa.reservation.usecase.port.in.ReservationAnonymiser;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;
import java.time.Instant;

public final class AnonymiseReservations implements ReservationAnonymiser {

    private final ReservationRepository reservations;
    private final Clock clock;

    public AnonymiseReservations(ReservationRepository reservations, Clock clock) {
        this.reservations = reservations;
        this.clock = clock;
    }

    /** 12 months after the Protection Window ends; a reservation with an open report or case is kept as it is. */
    @Override
    public ReservationAnonymisationResponse anonymiseDue(ReservationAnonymisationRequest request) {
        Instant cutoff = clock.instant().atZone(MalaysiaTime.ZONE).minusMonths(12).toInstant();
        int anonymised = 0;
        for (Reservation reservation : reservations.endedWithProtectionWindowOverBy(cutoff)) {
            if (reservation.openReports() == 0) {
                reservations.save(reservation.anonymise());
                anonymised++;
            }
        }
        return new ReservationAnonymisationResponse(anonymised);
    }
}
