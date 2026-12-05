package com.homa.reservation.usecase.port.out;

import com.homa.reservation.domain.CustomerId;
import com.homa.reservation.domain.ProviderId;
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

    /** The Requested reservations whose acceptance deadline is {@code now} or earlier (RES-17). */
    List<Reservation> findRequestedWithDeadlineReachedBy(Instant now);

    /**
     * The Reserved reservations whose job ended before {@code now} and that still have a reminder to complete the job
     * to send (HANDLE-4). Whether a reminder is due is the reservation's to say.
     */
    List<Reservation> findOverdueForCompletion(Instant now);

    /**
     * The Requested and Reserved reservations of a provider, whatever their job time: the ones a suspension ends
     * (REPORT-11).
     */
    List<Reservation> findOpenOfProvider(ProviderId provider);

    /** Every reservation of a customer. */
    List<Reservation> findOfCustomer(CustomerId customer);

    /**
     * The reservations that still hold an address and whose job ended at or before {@code before}: the ones that may be
     * due for anonymising. Whether one is due is the reservation's to say.
     */
    List<Reservation> findHoldingAddressWithJobEndedBy(Instant before);
}
