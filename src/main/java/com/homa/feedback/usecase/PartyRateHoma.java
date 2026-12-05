package com.homa.feedback.usecase;

import com.homa.feedback.domain.CompletedReservation;
import com.homa.feedback.domain.HomaRating;
import com.homa.feedback.domain.Party;
import com.homa.feedback.domain.ReservationId;
import com.homa.feedback.usecase.dto.RateHomaRequest;
import com.homa.feedback.usecase.dto.RateHomaResponse;
import com.homa.feedback.usecase.exception.ReservationNotFound;
import com.homa.feedback.usecase.port.in.HomaRater;
import com.homa.feedback.usecase.port.out.CompletedReservationRepository;
import java.time.Clock;

/**
 * The customer or the provider of a Completed reservation rates Homa. Feedback knows a reservation only once it is
 * Completed, so a rating before then, or from anyone who is not a party, finds no reservation (RATE-1).
 */
public final class PartyRateHoma implements HomaRater {

    private final CompletedReservationRepository reservations;
    private final Clock clock;

    public PartyRateHoma(CompletedReservationRepository reservations, Clock clock) {
        this.reservations = reservations;
        this.clock = clock;
    }

    @Override
    public RateHomaResponse rate(RateHomaRequest request) {
        CompletedReservation reservation = reservations.find(new ReservationId(request.reservationId()))
                .orElseThrow(() -> notYours(request.reservationId()));
        Party party = reservation.partyOf(request.account()).orElseThrow(() -> notYours(request.reservationId()));
        HomaRating rating = reservation.rate(party, request.stars(), request.comment(), clock.instant());
        reservations.save(reservation);
        return new RateHomaResponse(rating.reservationId().value(), party.name(), rating.stars());
    }

    private static ReservationNotFound notYours(String reservationId) {
        return new ReservationNotFound("There is no Completed reservation " + reservationId + " of yours to rate");
    }
}
