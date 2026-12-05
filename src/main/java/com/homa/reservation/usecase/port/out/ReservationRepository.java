package com.homa.reservation.usecase.port.out;

import com.homa.reservation.domain.Reservation;
import com.homa.reservation.domain.ReservationId;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ReservationRepository {

    Optional<Reservation> find(ReservationId id);

    /**
     * Stores a new reservation, or a change to one that was loaded. Fails with a concurrent change when another change
     * was recorded since the reservation was loaded, so the first change recorded wins (CHANGE-3).
     */
    void save(Reservation reservation);

    /** The Requested reservations whose acceptance deadline is before {@code now} (RES-17). */
    List<Reservation> findRequestedWithDeadlineBefore(Instant now);
}
