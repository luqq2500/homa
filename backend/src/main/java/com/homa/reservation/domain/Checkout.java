package com.homa.reservation.domain;

import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import com.homa.reservation.domain.exception.RuleViolation;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;

/**
 * What a customer picked, priced and checked before paying (RES-1 to RES-6, RES-28). It keeps the provider's terms, Homa's
 * values and the customer's address as they were at checkout (RES-8, P3). Its ID becomes the Reservation's ID.
 */
public record Checkout(
        String id,
        CustomerDetails customer,
        ProviderTerms terms,
        Set<String> jobs,
        TimeInterval jobTime,
        int helpers,
        HomaValues values,
        Instant startedAt,
        Money hoursFee,
        Money total) {

    public Checkout {
        jobs = Set.copyOf(jobs);
    }

    public static Checkout start(
            String id,
            CustomerDetails customer,
            ProviderTerms terms,
            Set<String> jobs,
            TimeInterval jobTime,
            int helpers,
            ProviderCapacity capacity,
            Instant now,
            HomaValues values) {
        if (!terms.reservable()) {
            throw new RuleViolation("SRCH-1", "Provider " + terms.providerId() + " can't be reserved");
        }
        if (jobs.isEmpty() || !terms.offersAll(jobs)) {
            throw new RuleViolation("RES-1", "A reservation has at least one of the provider's jobs");
        }
        if (!terms.covers(customer.city())) {
            throw new RuleViolation("RES-1", "The provider doesn't cover " + customer.city());
        }
        capacity.refusal(jobTime, helpers, now, values).ifPresent(r -> {
            throw new RuleViolation(r.rule(), r.reason());
        });
        Duration duration = Duration.between(jobTime.start(), jobTime.end());
        Money hoursFee = terms.hourlyRate().multipliedBy(duration.toMinutes() * helpers, 60);
        return new Checkout(id, customer, terms, jobs, jobTime, helpers, values, now, hoursFee, hoursFee.plus(terms.travelFee()));
    }

    /** Base Cancellation Fee: the hourly rate x helpers x 1 hour. */
    public Money baseCancellationFee() {
        return terms.baseCancellationFee(helpers);
    }
}
