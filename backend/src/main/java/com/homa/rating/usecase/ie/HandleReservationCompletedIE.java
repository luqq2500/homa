package com.homa.rating.usecase.ie;

import com.homa.ie.events.ReservationCompletedIE;
import com.homa.rating.domain.ReservationRatings;
import com.homa.rating.usecase.port.in.ReservationCompletedIEHandler;
import com.homa.rating.usecase.port.out.RatingNotifier;
import com.homa.rating.usecase.port.out.ReservationRatingsRepository;

public final class HandleReservationCompletedIE implements ReservationCompletedIEHandler {

    private final ReservationRatingsRepository ratings;
    private final RatingNotifier notifier;

    public HandleReservationCompletedIE(ReservationRatingsRepository ratings, RatingNotifier notifier) {
        this.ratings = ratings;
        this.notifier = notifier;
    }

    @Override
    public void handle(ReservationCompletedIE event) {
        if (ratings.find(event.reservationId()).isEmpty()) {
            ratings.save(ReservationRatings.forCompleted(event.reservationId(), event.customerId(), event.providerId()));
            notifier.askedToRateHoma(event.customerId(), event.providerId(), event.reservationId());
        }
    }
}
