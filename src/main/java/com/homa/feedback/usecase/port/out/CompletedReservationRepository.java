package com.homa.feedback.usecase.port.out;

import com.homa.feedback.domain.CompletedReservation;
import com.homa.feedback.domain.CustomerId;
import com.homa.feedback.domain.HomaRating;
import com.homa.feedback.domain.ReservationId;
import java.util.List;
import java.util.Optional;

public interface CompletedReservationRepository {

    Optional<CompletedReservation> find(ReservationId id);

    /** Stores the reservation with its ratings. A rating is never taken back, so saving only adds. */
    void save(CompletedReservation reservation);

    List<CompletedReservation> findOfCustomer(CustomerId customer);

    /** Every rating, the latest first. */
    List<HomaRating> ratings();
}
