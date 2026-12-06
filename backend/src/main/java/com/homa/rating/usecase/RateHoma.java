package com.homa.rating.usecase;

import com.homa.rating.domain.ReservationRatings;
import com.homa.rating.usecase.dto.HomaRatingRequest;
import com.homa.rating.usecase.dto.HomaRatingResponse;
import com.homa.rating.usecase.exception.NotInThisReservation;
import com.homa.rating.usecase.exception.RatingNotAllowed;
import com.homa.rating.usecase.port.in.HomaRater;
import com.homa.rating.usecase.port.out.ReservationRatingsRepository;
import java.time.Clock;

public final class RateHoma implements HomaRater {

    private final ReservationRatingsRepository ratings;
    private final Clock clock;

    public RateHoma(ReservationRatingsRepository ratings, Clock clock) {
        this.ratings = ratings;
        this.clock = clock;
    }

    @Override
    public HomaRatingResponse rate(HomaRatingRequest request) {
        ReservationRatings found = ratings.find(request.reservationId())
                .orElseThrow(() -> new RatingNotAllowed("Reservation " + request.reservationId() + " is not Completed"));
        ReservationRatings.Side side = ReservationRatings.Side.valueOf(request.ratedBy());
        String expected = side == ReservationRatings.Side.CUSTOMER ? found.customerId() : found.providerId();
        if (!expected.equals(request.raterId())) {
            throw new NotInThisReservation(request.raterId() + " is not the " + side + " of reservation " + found.reservationId());
        }
        ratings.save(found.rate(side, request.stars(), request.comment(), clock.instant()));
        return new HomaRatingResponse(true);
    }
}
