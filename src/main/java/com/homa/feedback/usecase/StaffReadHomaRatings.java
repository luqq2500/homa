package com.homa.feedback.usecase;

import com.homa.feedback.usecase.dto.HomaRatingsResponse;
import com.homa.feedback.usecase.port.in.HomaRatingReader;
import com.homa.feedback.usecase.port.out.CompletedReservationRepository;

/** Homa's staff read the ratings. Who counts as staff is decided at the door, so the ratings never reach a party (RATE-2). */
public final class StaffReadHomaRatings implements HomaRatingReader {

    private final CompletedReservationRepository reservations;

    public StaffReadHomaRatings(CompletedReservationRepository reservations) {
        this.reservations = reservations;
    }

    @Override
    public HomaRatingsResponse read() {
        return new HomaRatingsResponse(reservations.ratings().stream()
                .map(rating -> new HomaRatingsResponse.Rating(
                        rating.reservationId().value(),
                        rating.party().name(),
                        rating.stars(),
                        rating.comment().orElse(null),
                        rating.ratedAt()))
                .toList());
    }
}
