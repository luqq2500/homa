package com.homa.reservation.domain;

import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import com.homa.reservation.domain.exception.RuleViolation;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * A customer's reservation of a provider's time. It is Requested when the payment is confirmed, Reserved when it is
 * accepted (or at once for an Instant provider), and ends Completed, or Withdrawn, Declined, Expired or Cancelled.
 * Its job details never change: a change is a new reservation (CNL-1, P2).
 */
public record Reservation(
        Checkout checkout,
        Status status,
        Instant requestedAt,
        Instant acceptanceDeadline,
        Instant reservedAt,
        Instant endedAt,
        Cause cause,
        MoneyOutcome outcome,
        List<String> completionMedia,
        int completionRemindersSent,
        int openReports,
        boolean anonymised) {

    public enum Status {
        REQUESTED,
        RESERVED,
        COMPLETED,
        WITHDRAWN,
        DECLINED,
        EXPIRED,
        CANCELLED
    }

    /** Why a reservation ended. */
    public enum Cause {
        COMPLETED,
        WITHDRAWN_BY_CUSTOMER,
        DECLINED_BY_PROVIDER,
        EXPIRED,
        CANCELLED_BY_CUSTOMER,
        CANCELLED_BY_PROVIDER,
        PROVIDER_NO_SHOW,
        CUSTOMER_NO_SHOW,
        PROVIDER_SUSPENDED
    }

    public Reservation {
        completionMedia = List.copyOf(completionMedia);
    }

    /**
     * The payment is confirmed: Requested, with its acceptance deadline of 24 hours or 1 hour before the job start,
     * whichever is first (RES-14). An Instant provider's reservation is Reserved at once (RES-12).
     */
    public static Reservation requested(Checkout checkout, Instant at) {
        Instant deadline = earlier(at.plus(checkout.values().acceptanceWindow()), checkout.jobTime().start().minus(checkout.values().acceptanceMargin()));
        boolean instant = checkout.terms().policy() == AcceptancePolicy.INSTANT;
        return new Reservation(checkout, instant ? Status.RESERVED : Status.REQUESTED, at, deadline, instant ? at : null, null, null, null, List.of(), 0, 0, false);
    }

    private static Instant earlier(Instant a, Instant b) {
        return a.isBefore(b) ? a : b;
    }

    public String id() {
        return checkout.id();
    }

    public TimeInterval jobTime() {
        return checkout.jobTime();
    }

    public Money total() {
        return checkout.total();
    }

    public boolean isOpen() {
        return status == Status.REQUESTED || status == Status.RESERVED;
    }

    /** From the job start until 24 hours after the job end (Definitions). */
    public TimeInterval protectionWindow() {
        return new TimeInterval(jobTime().start(), jobTime().end().plus(checkout.values().protectionWindowAfterJobEnd()));
    }

    /** The customer as the provider may see them now (RES-31). */
    public CustomerDetailsForProvider customerDetailsForProvider() {
        CustomerDetails customer = checkout.customer();
        boolean addressShown = status == Status.RESERVED || status == Status.COMPLETED;
        return new CustomerDetailsForProvider(customer.name(), customer.city(), addressShown ? customer.address() : null, addressShown ? customer.arrivalNote() : null);
    }

    // ---- the provider answers a Request ---------------------------------------------------------------------

    /** The provider accepts a Requested reservation by its deadline (RES-13). The first of an acceptance and a withdrawal wins (CNL-3). */
    public Reservation accept(Instant now) {
        requireStatus(Status.REQUESTED, "CNL-3", "Only a Requested reservation can be accepted, and this one is " + status);
        if (!now.isBefore(acceptanceDeadline)) {
            throw new RuleViolation("RES-14", "The acceptance deadline " + acceptanceDeadline + " has passed");
        }
        return new Reservation(checkout, Status.RESERVED, requestedAt, acceptanceDeadline, now, null, null, null, completionMedia, completionRemindersSent, openReports, anonymised);
    }

    /** The provider declines: the customer is refunded in full (RES-16). */
    public Reservation decline(Instant now) {
        requireStatus(Status.REQUESTED, "RES-16", "Only a Requested reservation can be declined, and this one is " + status);
        return ended(Status.DECLINED, Cause.DECLINED_BY_PROVIDER, MoneyOutcome.fullRefund(total()), now);
    }

    /** A request not accepted by its deadline expires, and the customer is refunded in full (RES-15). */
    public Reservation expire(Instant now) {
        requireStatus(Status.REQUESTED, "RES-15", "Only a Requested reservation can expire, and this one is " + status);
        if (now.isBefore(acceptanceDeadline)) {
            throw new RuleViolation("RES-15", "The acceptance deadline " + acceptanceDeadline + " has not passed");
        }
        return ended(Status.EXPIRED, Cause.EXPIRED, MoneyOutcome.fullRefund(total()), now);
    }

    // ---- the customer or the provider ends it ---------------------------------------------------------------

    /** The customer withdraws a Requested reservation for free (CNL-2). */
    public Reservation withdraw(Instant now) {
        requireStatus(Status.REQUESTED, "CNL-2", "Only a Requested reservation can be withdrawn, and this one is " + status);
        return ended(Status.WITHDRAWN, Cause.WITHDRAWN_BY_CUSTOMER, MoneyOutcome.fullRefund(total()), now);
    }

    /**
     * What cancelling a Reserved reservation would cost the customer now (F8): nothing until 24 hours before the job start
     * (CNL-4), the Base Cancellation Fee until the job start (CNL-5), and that plus the travel fee after it (CNL-6).
     */
    public MoneyOutcome cancellationOutcome(Instant now) {
        requireStatus(Status.RESERVED, "CNL-4", "Only a Reserved reservation can be cancelled, and this one is " + status);
        if (!now.isBefore(jobTime().end())) {
            throw new RuleViolation("CNL-8", "A customer can't cancel after the job end");
        }
        Instant freeUntil = jobTime().start().minus(checkout.values().freeCancellationNotice());
        if (now.isBefore(freeUntil)) {
            return MoneyOutcome.fullRefund(total());
        }
        if (now.isBefore(jobTime().start())) {
            return MoneyOutcome.customerPays(total(), checkout.baseCancellationFee());
        }
        return MoneyOutcome.customerPays(total(), checkout.baseCancellationFee().plus(checkout.terms().travelFee()));
    }

    public Reservation cancelByCustomer(Instant now) {
        return ended(Status.CANCELLED, Cause.CANCELLED_BY_CUSTOMER, cancellationOutcome(now), now);
    }

    /** When a provider cancels a Reserved reservation, the customer is refunded in full (CNL-10). */
    public Reservation cancelByProvider(Instant now) {
        requireStatus(Status.RESERVED, "CNL-10", "Only a Reserved reservation can be cancelled, and this one is " + status);
        if (!now.isBefore(jobTime().end())) {
            throw new RuleViolation("CNL-10", "A provider can't cancel after the job end; it marks the reservation Completed");
        }
        return ended(Status.CANCELLED, Cause.CANCELLED_BY_PROVIDER, MoneyOutcome.fullRefund(total()), now);
    }

    // ---- the job is done --------------------------------------------------------------------------------------

    /** The provider marks it Completed after the job end with at least one item of live media; the booked hours are paid (RES-18, RES-19). */
    public Reservation complete(Instant now, List<String> media) {
        requireStatus(Status.RESERVED, "RES-19", "Only a Reserved reservation can be completed, and this one is " + status);
        if (now.isBefore(jobTime().end())) {
            throw new RuleViolation("RES-19", "A reservation is marked Completed after the job end");
        }
        if (media.isEmpty()) {
            throw new RuleViolation("RES-19", "Completion needs at least one item of live media");
        }
        return new Reservation(checkout, Status.COMPLETED, requestedAt, acceptanceDeadline, reservedAt, now, Cause.COMPLETED, MoneyOutcome.fullPayout(total()), media, completionRemindersSent, openReports, anonymised);
    }

    /** A reservation not yet marked Completed reminds the provider at the job end and 2 hours later (RES-21). */
    public boolean completionReminderDue(Instant now) {
        return status == Status.RESERVED && nextReminderAt().map(dueAt -> !now.isBefore(dueAt)).orElse(false);
    }

    /** The first reminder is due at the job end, the second 2 hours later; there are no more (RES-21). */
    private Optional<Instant> nextReminderAt() {
        return switch (completionRemindersSent) {
            case 0 -> Optional.of(jobTime().end());
            case 1 -> Optional.of(jobTime().end().plus(checkout.values().completionReminderDelay()));
            default -> Optional.empty();
        };
    }

    public Reservation completionReminderSent() {
        return new Reservation(checkout, status, requestedAt, acceptanceDeadline, reservedAt, endedAt, cause, outcome, completionMedia, completionRemindersSent + 1, openReports, anonymised);
    }

    // ---- the outcomes of reports and suspensions --------------------------------------------------------------

    /** A confirmed Provider No Show refunds the customer in full, even after the reservation was marked Completed (RPT-6, RPT-7). */
    public Reservation providerNoShowConfirmed(Instant now) {
        if (status != Status.RESERVED && status != Status.COMPLETED) {
            throw new RuleViolation("RPT-6", "A Provider No Show applies to a Reserved or Completed reservation, and this one is " + status);
        }
        return new Reservation(checkout, Status.CANCELLED, requestedAt, acceptanceDeadline, reservedAt, now, Cause.PROVIDER_NO_SHOW, MoneyOutcome.fullRefund(total()), completionMedia, completionRemindersSent, openReports, anonymised);
    }

    /** A confirmed Customer No Show cancels the reservation; the customer pays the Base Cancellation Fee + the travel fee (RPT-10). */
    public Reservation customerNoShowConfirmed(Instant now) {
        requireStatus(Status.RESERVED, "RPT-10", "A Customer No Show applies to a Reserved reservation, and this one is " + status);
        Money fee = checkout.baseCancellationFee().plus(checkout.terms().travelFee());
        return ended(Status.CANCELLED, Cause.CUSTOMER_NO_SHOW, MoneyOutcome.customerPays(total(), fee), now);
    }

    /** A suspended provider's reservations that haven't ended are cancelled with a full refund; a job in progress stops (RPT-13). */
    public Reservation cancelBecauseProviderIsSuspended(Instant now) {
        if (!isOpen() || !now.isBefore(jobTime().end())) {
            throw new RuleViolation("RPT-13", "Only a reservation that hasn't ended is cancelled by a suspension, and this one is " + status);
        }
        return ended(Status.CANCELLED, Cause.PROVIDER_SUSPENDED, MoneyOutcome.fullRefund(total()), now);
    }

    // ---- reports and personal data ----------------------------------------------------------------------------

    public Reservation reportOpened() {
        return new Reservation(checkout, status, requestedAt, acceptanceDeadline, reservedAt, endedAt, cause, outcome, completionMedia, completionRemindersSent, openReports + 1, anonymised);
    }

    public Reservation reportResolved() {
        return new Reservation(checkout, status, requestedAt, acceptanceDeadline, reservedAt, endedAt, cause, outcome, completionMedia, completionRemindersSent, Math.max(0, openReports - 1), anonymised);
    }

    /**
     * Clears the customer's address, arrival note and name and the completion media, keeping the IDs and the money
     * (Compliance list). A reservation with an open report or case is kept as it is.
     */
    public Reservation anonymise() {
        CustomerDetails cleared = new CustomerDetails(checkout.customer().customerId(), null, null, checkout.customer().city(), null);
        Checkout anonymisedCheckout = new Checkout(checkout.id(), cleared, checkout.terms(), checkout.jobs(), checkout.jobTime(), checkout.helpers(),
                checkout.values(), checkout.startedAt(), checkout.hoursFee(), checkout.total());
        return new Reservation(anonymisedCheckout, status, requestedAt, acceptanceDeadline, reservedAt, endedAt, cause, outcome, List.of(), completionRemindersSent, openReports, true);
    }

    // ---- helpers ----------------------------------------------------------------------------------------------

    private void requireStatus(Status expected, String rule, String message) {
        if (status != expected) {
            throw new RuleViolation(rule, message);
        }
    }

    private Reservation ended(Status newStatus, Cause newCause, MoneyOutcome newOutcome, Instant at) {
        return new Reservation(checkout, newStatus, requestedAt, acceptanceDeadline, reservedAt, at, newCause, newOutcome, completionMedia, completionRemindersSent, openReports, anonymised);
    }
}
