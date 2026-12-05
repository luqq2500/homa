package com.homa.reservation.domain;

import com.homa.kernel.Money;
import com.homa.reservation.domain.exception.CannotReserve;
import com.homa.reservation.domain.exception.ReservationRuleViolation;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * A homeowner's paid claim on a provider's time. It exists only once the payment is confirmed, and starts Requested
 * (RES-8). It is Reserved at once when the provider takes reservations Instant (RES-14), and when the provider accepts
 * it by the deadline when the provider takes Requests (RES-15). A reservation cannot be edited (CHANGE-1): the booking it
 * keeps, in {@link #checkout()}, never changes, and the only things that happen to it are the ones below.
 *
 * <p>Two changes that happen together are decided by the order they are recorded in: the second finds the reservation
 * as the first left it (CHANGE-3). {@link #version()} is how the store tells.
 */
public final class Reservation {

    private final Checkout checkout;
    private ReservationStatus status;
    private final Instant requestedAt;
    private final Instant acceptanceDeadline;
    private Instant endedAt;
    private final long version;

    private Reservation(
            Checkout checkout,
            ReservationStatus status,
            Instant requestedAt,
            Instant acceptanceDeadline,
            Instant endedAt,
            long version) {
        this.checkout = Objects.requireNonNull(checkout, "checkout");
        this.status = Objects.requireNonNull(status, "status");
        this.requestedAt = Objects.requireNonNull(requestedAt, "requestedAt");
        this.acceptanceDeadline = acceptanceDeadline;
        this.endedAt = endedAt;
        this.version = version;
    }

    /**
     * The payment for {@code checkout} was confirmed at {@code confirmedAt}. {@code provider} is what Homa knows of the
     * provider now: if it cannot be reserved any more, or the job is now too close for its minimum notice, the checkout
     * cannot become a reservation.
     */
    public static Reservation request(Checkout checkout, ProviderTerms provider, Instant confirmedAt) {
        if (!provider.reservable()) {
            throw new CannotReserve(RejectionReason.NOT_RESERVABLE, "This provider cannot be reserved right now");
        }
        ReservationTerms terms = checkout.terms();
        if (Duration.between(confirmedAt, checkout.job().start()).compareTo(terms.minimumNotice()) < 0) {
            throw new CannotReserve(
                    RejectionReason.NOT_RESERVABLE, "There is too little time left before the job to reserve it");
        }
        if (terms.acceptancePolicy() == AcceptancePolicy.INSTANT) {
            return new Reservation(checkout, ReservationStatus.RESERVED, confirmedAt, null, null, 0);
        }
        return new Reservation(checkout, ReservationStatus.REQUESTED, confirmedAt, deadlineFor(checkout, confirmedAt), null, 0);
    }

    /** The earlier of the window after the request and the lead before the job start (RES-16). */
    private static Instant deadlineFor(Checkout checkout, Instant requestedAt) {
        HomaValues homa = checkout.terms().homa();
        Instant afterTheWindow = requestedAt.plus(homa.acceptanceWindow());
        Instant beforeTheJob = checkout.job().start().minus(homa.acceptanceLead());
        return afterTheWindow.isBefore(beforeTheJob) ? afterTheWindow : beforeTheJob;
    }

    /** Rebuilds a stored reservation. */
    public static Reservation restore(
            Checkout checkout,
            ReservationStatus status,
            Instant requestedAt,
            Instant acceptanceDeadline,
            Instant endedAt,
            long version) {
        return new Reservation(checkout, status, requestedAt, acceptanceDeadline, endedAt, version);
    }

    /** The provider accepts a request by its deadline, and the reservation is Reserved (RES-15). */
    public void accept(Instant now) {
        requireRequested("accepted");
        if (now.isAfter(acceptanceDeadline)) {
            throw new ReservationRuleViolation("The deadline to accept this reservation has passed");
        }
        status = ReservationStatus.RESERVED;
    }

    /** The provider declines a request: the homeowner is refunded in full (HANDLE-1). */
    public MoneyOutcome decline(Instant now) {
        requireRequested("declined");
        return end(ReservationStatus.DECLINED, now);
    }

    /** The homeowner withdraws a request for free: refunded in full (CHANGE-2). */
    public MoneyOutcome withdraw(Instant now) {
        requireRequested("withdrawn");
        return end(ReservationStatus.WITHDRAWN, now);
    }

    /** A request the provider did not answer by its deadline expires, and the homeowner is refunded in full (RES-17). */
    public MoneyOutcome expire(Instant now) {
        requireRequested("expired");
        if (!now.isAfter(acceptanceDeadline)) {
            throw new ReservationRuleViolation("The deadline to accept this reservation has not passed yet");
        }
        return end(ReservationStatus.EXPIRED, now);
    }

    private void requireRequested(String what) {
        if (status != ReservationStatus.REQUESTED) {
            throw new ReservationRuleViolation(
                    "Only a Requested reservation can be " + what + ". This one is " + status.label());
        }
    }

    private MoneyOutcome end(ReservationStatus ended, Instant now) {
        status = ended;
        endedAt = now;
        return MoneyOutcome.fullRefund(checkout.total());
    }

    public ReservationId id() {
        return checkout.id();
    }

    /** What was booked: the jobs, the job time, the helpers, the address, the terms and the Total. */
    public Checkout checkout() {
        return checkout;
    }

    public ReservationStatus status() {
        return status;
    }

    public Instant requestedAt() {
        return requestedAt;
    }

    /** Set only for a reservation that waited for the provider to accept it. */
    public Optional<Instant> acceptanceDeadline() {
        return Optional.ofNullable(acceptanceDeadline);
    }

    public Optional<Instant> endedAt() {
        return Optional.ofNullable(endedAt);
    }

    public long version() {
        return version;
    }

    public Money total() {
        return checkout.total();
    }
}
