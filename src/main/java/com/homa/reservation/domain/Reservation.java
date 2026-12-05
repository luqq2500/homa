package com.homa.reservation.domain;

import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import com.homa.reservation.domain.exception.CannotReserve;
import com.homa.reservation.domain.exception.ReservationRuleViolation;
import java.time.Duration;
import java.time.Instant;
import java.time.Period;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * A customer's paid claim on a provider's time. It exists only once the payment is confirmed, and starts Requested
 * (RES-8). It is Reserved at once when the provider takes reservations Instant (RES-14), and when the provider accepts
 * it by the deadline when the provider takes Requests (RES-15). A reservation cannot be edited (CHANGE-1): the booking it
 * keeps, in {@link #checkout()}, never changes, and the only things that happen to it are the ones below.
 *
 * <p>Two changes that happen together are decided by the order they are recorded in: the second finds the reservation
 * as the first left it (CHANGE-3). {@link #version()} is how the store tells.
 */
public final class Reservation {

    /** How long after its Protection Window ends a reservation keeps the customer's address, the arrival note and the photos. */
    private static final Period RETENTION = Period.ofMonths(12);

    private final Checkout checkout;
    private ReservationStatus status;
    private final Instant requestedAt;
    private final Instant acceptanceDeadline;
    private Instant endedAt;
    private EndCause endCause;
    private List<String> afterPhotos;
    private int remindersSent;
    private final long version;

    private Reservation(
            Checkout checkout,
            ReservationStatus status,
            Instant requestedAt,
            Instant acceptanceDeadline,
            Instant endedAt,
            EndCause endCause,
            List<String> afterPhotos,
            int remindersSent,
            long version) {
        this.checkout = Objects.requireNonNull(checkout, "checkout");
        this.status = Objects.requireNonNull(status, "status");
        this.requestedAt = Objects.requireNonNull(requestedAt, "requestedAt");
        this.acceptanceDeadline = acceptanceDeadline;
        this.endedAt = endedAt;
        this.endCause = endCause;
        this.afterPhotos = List.copyOf(afterPhotos);
        this.remindersSent = remindersSent;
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
            return new Reservation(checkout, ReservationStatus.RESERVED, confirmedAt, null, null, null, List.of(), 0, 0);
        }
        return new Reservation(
                checkout,
                ReservationStatus.REQUESTED,
                confirmedAt,
                deadlineFor(checkout, confirmedAt),
                null,
                null,
                List.of(),
                0,
                0);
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
            EndCause endCause,
            List<String> afterPhotos,
            int remindersSent,
            long version) {
        return new Reservation(
                checkout,
                status,
                requestedAt,
                acceptanceDeadline,
                endedAt,
                endCause,
                afterPhotos,
                remindersSent,
                version);
    }

    /** The provider accepts a request before its deadline, and the reservation is Reserved (RES-15). The deadline itself is too late. */
    public void accept(Instant now) {
        requireRequested("accepted");
        requireBeforeTheDeadline(now);
        status = ReservationStatus.RESERVED;
    }

    /** The provider declines a request before its deadline: the customer is refunded in full (HANDLE-1). */
    public MoneyOutcome decline(Instant now) {
        requireRequested("declined");
        requireBeforeTheDeadline(now);
        return end(ReservationStatus.DECLINED, now);
    }

    private void requireBeforeTheDeadline(Instant now) {
        if (!now.isBefore(acceptanceDeadline)) {
            throw new ReservationRuleViolation("The deadline to answer this reservation has been reached");
        }
    }

    /** The customer withdraws a request for free: refunded in full (CHANGE-2). */
    public MoneyOutcome withdraw(Instant now) {
        requireRequested("withdrawn");
        return end(ReservationStatus.WITHDRAWN, now);
    }

    /** A request the provider did not answer by its deadline expires, and the customer is refunded in full (RES-17). */
    public MoneyOutcome expire(Instant now) {
        requireRequested("expired");
        if (now.isBefore(acceptanceDeadline)) {
            throw new ReservationRuleViolation("The deadline to accept this reservation has not been reached yet");
        }
        return end(ReservationStatus.EXPIRED, now);
    }

    /**
     * What cancelling costs the customer if it is done at {@code now}, without cancelling (CHANGE-4, CHANGE-5, CHANGE-6).
     * Free until 24 hours before the job start, which is already the fee's first instant; the Base Cancellation Fee after that; and the Base
     * Cancellation Fee plus the travel fee once the job has started.
     */
    public MoneyOutcome quoteCancellation(Instant now) {
        requireCancellable(now);
        return customerCancellationOutcome(now);
    }

    /** The customer cancels a Reserved reservation and pays what {@link #quoteCancellation} said (CHANGE-4 to CHANGE-6). */
    public MoneyOutcome cancelByCustomer(Instant now) {
        MoneyOutcome outcome = quoteCancellation(now);
        cancelled(EndCause.CUSTOMER_CANCELLED, now);
        return outcome;
    }

    /** The provider cancels a Reserved reservation: the customer is refunded in full (HANDLE-2). */
    public MoneyOutcome cancelByProvider(Instant now) {
        requireCancellable(now);
        cancelled(EndCause.PROVIDER_CANCELLED, now);
        return MoneyOutcome.fullRefund(checkout.total());
    }

    private void requireCancellable(Instant now) {
        if (status != ReservationStatus.RESERVED) {
            throw new ReservationRuleViolation(
                    "Only a Reserved reservation can be cancelled. This one is " + status.label());
        }
        if (!now.isBefore(checkout.job().end())) {
            throw new ReservationRuleViolation("The job has ended, so it can only be marked Completed");
        }
    }

    private MoneyOutcome customerCancellationOutcome(Instant now) {
        ReservationTerms terms = checkout.terms();
        Instant freeUntil = checkout.job().start().minus(terms.homa().freeCancellationCutoff());
        if (now.isBefore(freeUntil)) {
            return MoneyOutcome.fullRefund(checkout.total());
        }
        if (now.isBefore(checkout.job().start())) {
            return MoneyOutcome.customerPays(checkout.total(), terms.baseCancellationFee());
        }
        return customerPaysForAJobThatStarted();
    }

    /** The Base Cancellation Fee plus the travel fee: what a customer pays once the job has started, or is not there (CHANGE-6, REPORT-8). */
    private MoneyOutcome customerPaysForAJobThatStarted() {
        ReservationTerms terms = checkout.terms();
        return MoneyOutcome.customerPays(checkout.total(), terms.baseCancellationFee().plus(terms.travelFee()));
    }

    /**
     * Support confirmed a Provider No Show: the team did not come, or left before the job end without the provider
     * cancelling. The customer is refunded in full (REPORT-6). It counts after the job start, and even once the job was
     * marked Completed, when the reservation becomes Cancelled (REPORT-7).
     */
    public MoneyOutcome confirmProviderNoShow(Instant now) {
        if (status != ReservationStatus.RESERVED && status != ReservationStatus.COMPLETED) {
            throw new ReservationRuleViolation(
                    "Only a Reserved or Completed reservation can have a Provider No Show. This one is " + status.label());
        }
        requireJobStarted(now);
        cancelled(EndCause.PROVIDER_NO_SHOW, now);
        return MoneyOutcome.fullRefund(checkout.total());
    }

    /**
     * Support confirmed a Customer No Show: the customer was not there. The reservation becomes Cancelled, and the
     * customer pays the Base Cancellation Fee plus the travel fee (REPORT-8).
     */
    public MoneyOutcome confirmCustomerNoShow(Instant now) {
        if (status != ReservationStatus.RESERVED) {
            throw new ReservationRuleViolation(
                    "Only a Reserved reservation can have a Customer No Show. This one is " + status.label());
        }
        requireJobStarted(now);
        cancelled(EndCause.CUSTOMER_NO_SHOW, now);
        return customerPaysForAJobThatStarted();
    }

    /**
     * The provider was suspended: a Requested or Reserved reservation is Cancelled and the customer is refunded in full,
     * whether the job is yet to start or in progress (REPORT-11). It does not count as a cancellation by the provider.
     */
    public MoneyOutcome stopForSuspension(Instant now) {
        if (status != ReservationStatus.REQUESTED && status != ReservationStatus.RESERVED) {
            throw new ReservationRuleViolation(
                    "Only a Requested or Reserved reservation is stopped by a suspension. This one is " + status.label());
        }
        cancelled(EndCause.SUSPENDED, now);
        return MoneyOutcome.fullRefund(checkout.total());
    }

    private void requireJobStarted(Instant now) {
        if (now.isBefore(checkout.job().start())) {
            throw new ReservationRuleViolation("The job has not started yet");
        }
    }

    private void cancelled(EndCause cause, Instant now) {
        status = ReservationStatus.CANCELLED;
        endCause = cause;
        endedAt = now;
    }

    /**
     * The provider marks the job Completed after the job end, with at least one after-photo. The customer does not
     * confirm it (HANDLE-3). The customer pays for the hours booked, even if the team finished early (JOB-2), so the
     * provider earns the whole Total.
     */
    public MoneyOutcome complete(Instant now, List<String> photos) {
        if (status != ReservationStatus.RESERVED) {
            throw new ReservationRuleViolation(
                    "Only a Reserved reservation can be completed. This one is " + status.label());
        }
        if (now.isBefore(checkout.job().end())) {
            throw new ReservationRuleViolation("The job has not ended yet");
        }
        afterPhotos = requireAfterPhotos(photos);
        status = ReservationStatus.COMPLETED;
        endedAt = now;
        return MoneyOutcome.paidInFull(checkout.total());
    }

    private static List<String> requireAfterPhotos(List<String> photos) {
        if (photos == null || photos.isEmpty()) {
            throw new ReservationRuleViolation("Add at least one after-photo to complete the job");
        }
        if (photos.stream().anyMatch(Reservation::isBlank)) {
            throw new ReservationRuleViolation("Every after-photo needs its key");
        }
        return List.copyOf(photos);
    }

    private static boolean isBlank(String key) {
        return key == null || key.isBlank();
    }

    /**
     * From the job start until 24 hours after the job end: the time a report can be made, and the time a payout waits
     * (REPORT-1, PAID-2, PAID-4).
     */
    public TimeInterval protectionWindow() {
        return new TimeInterval(
                checkout.job().start(),
                checkout.job().end().plus(checkout.terms().homa().protectionWindowExtension()));
    }

    /**
     * Clears the address, the arrival note and the photos twelve months after the Protection Window ended, unless the
     * reservation is in an open report: it stays whole until the report is resolved. The IDs, the times and the money
     * stay. True when something was cleared now (Compliance: retention).
     */
    public boolean anonymise(Instant now, boolean inAnOpenReport) {
        if (inAnOpenReport || isAnonymised() || now.isBefore(personalDataExpiresAt())) {
            return false;
        }
        clearPersonalData();
        return true;
    }

    /**
     * The customer's account was deleted: a reservation that ended loses its address, arrival note and photos at once.
     * One that is still open keeps them, because the job still needs the address. True when something was cleared.
     */
    public boolean anonymiseForDeletedCustomer() {
        if (endedAt == null || isAnonymised()) {
            return false;
        }
        clearPersonalData();
        return true;
    }

    /** When the address, the arrival note and the photos are cleared: twelve months after the Protection Window ends, in Malaysian time. */
    public Instant personalDataExpiresAt() {
        return protectionWindow().end().atZone(MalaysiaTime.ZONE).plus(RETENTION).toInstant();
    }

    public boolean isAnonymised() {
        return checkout.address().isRemoved();
    }

    private void clearPersonalData() {
        checkout.removeAddress();
        afterPhotos = List.of();
    }

    /**
     * True when a reservation that is still Reserved has a job that ended, and the next reminder to mark it Completed
     * is due: at the job end, and 2 hours later (HANDLE-4).
     */
    public boolean completionReminderDue(Instant now) {
        List<Duration> reminders = checkout.terms().homa().completionReminders();
        return status == ReservationStatus.RESERVED
                && remindersSent < reminders.size()
                && !now.isBefore(checkout.job().end().plus(reminders.get(remindersSent)));
    }

    /**
     * The provider was reminded at {@code now}. Every reminder whose time has come counts as sent, so a provider who
     * could not be reached for a while is reminded once, not once for each reminder that was missed.
     */
    public void completionReminderSent(Instant now) {
        if (!completionReminderDue(now)) {
            throw new ReservationRuleViolation("No reminder to complete this job is due");
        }
        Instant end = checkout.job().end();
        remindersSent = (int) checkout.terms().homa().completionReminders().stream()
                .filter(reminder -> !now.isBefore(end.plus(reminder)))
                .count();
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

    /** When the reservation reached a final status: completed, withdrawn, declined, expired or cancelled. */
    public Optional<Instant> endedAt() {
        return Optional.ofNullable(endedAt);
    }

    /** Whether it ended without the job having started: withdrawn, declined, expired or cancelled before the start (CHAT-5). */
    public boolean endedBeforeStart() {
        return endedAt != null && endedAt.isBefore(checkout.job().start());
    }

    /** Who cancelled it, once it is Cancelled. */
    public Optional<EndCause> endCause() {
        return Optional.ofNullable(endCause);
    }

    /** The photos the provider completed the job with, once it is Completed. */
    public List<String> afterPhotos() {
        return afterPhotos;
    }

    /** How many of the reminders to complete the job were sent. */
    public int remindersSent() {
        return remindersSent;
    }

    public long version() {
        return version;
    }

    public Money total() {
        return checkout.total();
    }
}
