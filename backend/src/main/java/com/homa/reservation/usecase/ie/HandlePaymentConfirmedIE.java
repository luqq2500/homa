package com.homa.reservation.usecase.ie;

import com.homa.ie.events.CheckoutRejectedIE;
import com.homa.ie.events.PaymentConfirmedIE;
import com.homa.ie.events.ReservationRequestedIE;
import com.homa.reservation.domain.AcceptancePolicy;
import com.homa.reservation.domain.Checkout;
import com.homa.reservation.domain.CustomerSchedule;
import com.homa.reservation.domain.ProviderCapacity;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.domain.exception.RuleViolation;
import com.homa.reservation.usecase.port.in.PaymentConfirmedIEHandler;
import com.homa.reservation.usecase.port.out.CheckoutRepository;
import com.homa.reservation.usecase.port.out.CustomerScheduleRepository;
import com.homa.reservation.usecase.port.out.ProviderCapacityRepository;
import com.homa.reservation.usecase.port.out.ReservationIEPublisher;
import com.homa.reservation.usecase.port.out.ReservationNotifier;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Payments count in the order Homa records their confirmations: the handler runs them one at a time, so the first claim on
 * the helpers wins and a payment that no longer fits is refunded in full (RES-10).
 */
public final class HandlePaymentConfirmedIE implements PaymentConfirmedIEHandler {

    private final CheckoutRepository checkouts;
    private final ReservationRepository reservations;
    private final ProviderCapacityRepository capacities;
    private final CustomerScheduleRepository schedules;
    private final ReservationIEPublisher publisher;
    private final ReservationNotifier notifier;
    private final Clock clock;

    public HandlePaymentConfirmedIE(
            CheckoutRepository checkouts,
            ReservationRepository reservations,
            ProviderCapacityRepository capacities,
            CustomerScheduleRepository schedules,
            ReservationIEPublisher publisher,
            ReservationNotifier notifier,
            Clock clock) {
        this.checkouts = checkouts;
        this.reservations = reservations;
        this.capacities = capacities;
        this.schedules = schedules;
        this.publisher = publisher;
        this.notifier = notifier;
        this.clock = clock;
    }

    @Override
    public void handle(PaymentConfirmedIE event) {
        Optional<Checkout> found = checkouts.find(event.checkoutId());
        if (found.isEmpty() || reservations.find(event.checkoutId()).isPresent()) {
            return;
        }
        Checkout checkout = found.get();
        String customerId = checkout.customer().customerId();
        Instant now = clock.instant();
        ProviderCapacity capacity;
        CustomerSchedule schedule;
        try {
            capacity = capacities.find(checkout.terms().providerId())
                    .orElseThrow(() -> new RuleViolation("RES-10", "The provider is no longer known"))
                    .claim(checkout.id(), checkout.helpers(), checkout.jobTime());
            schedule = schedules.of(customerId).add(checkout.id(), checkout.jobTime());
        } catch (RuleViolation noLongerFits) {
            publisher.publish(new CheckoutRejectedIE(UUID.randomUUID(), now, checkout.id(), customerId, noLongerFits.getMessage()));
            notifier.customerToldPaymentRefunded(checkout.id(), customerId);
            return;
        }
        Reservation reservation = Reservation.requested(checkout, now);
        capacities.save(capacity);
        schedules.save(schedule);
        reservations.save(reservation);
        boolean reservedAtOnce = checkout.terms().policy() == AcceptancePolicy.INSTANT;
        publisher.publish(new ReservationRequestedIE(
                UUID.randomUUID(), now, reservation.id(), customerId, checkout.terms().providerId(), checkout.jobTime(), reservedAtOnce));
        if (reservedAtOnce) {
            notifier.customerToldReserved(reservation);
        } else {
            notifier.providerToldOfRequest(reservation);
        }
    }
}
