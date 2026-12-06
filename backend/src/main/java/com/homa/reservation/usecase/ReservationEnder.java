package com.homa.reservation.usecase;

import com.homa.ie.events.ReservationCompletedIE;
import com.homa.ie.events.ReservationEndedIE;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.port.out.CustomerScheduleRepository;
import com.homa.reservation.usecase.port.out.ProviderCapacityRepository;
import com.homa.reservation.usecase.port.out.ReservationIEPublisher;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;
import java.util.UUID;

/**
 * What every end of a reservation does besides the change itself: saves it, frees the helpers it held (CAL-3), frees the
 * customer's time (RES-9) and tells the other contexts how it ended.
 */
public final class ReservationEnder {

    private final ReservationRepository reservations;
    private final ProviderCapacityRepository capacities;
    private final CustomerScheduleRepository schedules;
    private final ReservationIEPublisher publisher;
    private final Clock clock;

    public ReservationEnder(
            ReservationRepository reservations,
            ProviderCapacityRepository capacities,
            CustomerScheduleRepository schedules,
            ReservationIEPublisher publisher,
            Clock clock) {
        this.reservations = reservations;
        this.capacities = capacities;
        this.schedules = schedules;
        this.publisher = publisher;
        this.clock = clock;
    }

    /** A reservation that ended Withdrawn, Declined, Expired or Cancelled. */
    public void ended(Reservation reservation) {
        release(reservation);
        publisher.publish(new ReservationEndedIE(
                UUID.randomUUID(),
                clock.instant(),
                reservation.id(),
                reservation.checkout().customer().customerId(),
                reservation.checkout().terms().providerId(),
                reservation.status().name(),
                reservation.cause().name(),
                reservation.outcome().refundToCustomer(),
                reservation.outcome().earnedByProvider(),
                reservation.endedAt().isBefore(reservation.jobTime().start()),
                reservation.jobTime(),
                reservation.protectionWindow().end()));
    }

    /** A reservation the provider marked Completed. */
    public void completed(Reservation reservation) {
        release(reservation);
        publisher.publish(new ReservationCompletedIE(
                UUID.randomUUID(),
                clock.instant(),
                reservation.id(),
                reservation.checkout().customer().customerId(),
                reservation.checkout().terms().providerId(),
                reservation.total(),
                reservation.protectionWindow().end(),
                reservation.completionMedia()));
    }

    private void release(Reservation reservation) {
        reservations.save(reservation);
        capacities.find(reservation.checkout().terms().providerId()).ifPresent(c -> capacities.save(c.release(reservation.id())));
        String customerId = reservation.checkout().customer().customerId();
        schedules.save(schedules.of(customerId).remove(reservation.id()));
    }
}
