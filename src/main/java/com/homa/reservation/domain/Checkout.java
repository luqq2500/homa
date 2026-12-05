package com.homa.reservation.domain;

import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import com.homa.reservation.domain.exception.ReservationRuleViolation;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * A customer's quote for a provider's time: the jobs, the job time, the helpers, the address and the terms it was
 * priced against, kept as they were when the checkout started (RES-9). It becomes a reservation only when the payment
 * is confirmed; until then it holds no time, so a checkout can be abandoned for free.
 */
public final class Checkout {

    private static final Duration STEP = Duration.ofMinutes(15);

    private final ReservationId id;
    private final CustomerId customerId;
    private final ProviderId providerId;
    private final Set<String> jobs;
    private final TimeInterval job;
    private HomeAddress address;
    private final ReservationTerms terms;
    private final Money total;
    private final Instant startedAt;

    private Checkout(
            ReservationId id,
            CustomerId customerId,
            ProviderId providerId,
            Set<String> jobs,
            TimeInterval job,
            HomeAddress address,
            ReservationTerms terms,
            Money total,
            Instant startedAt) {
        this.id = Objects.requireNonNull(id, "id");
        this.customerId = Objects.requireNonNull(customerId, "customerId");
        this.providerId = Objects.requireNonNull(providerId, "providerId");
        this.jobs = Set.copyOf(jobs);
        if (this.jobs.isEmpty()) {
            throw new IllegalArgumentException("A reservation has at least one job");
        }
        this.job = Objects.requireNonNull(job, "job");
        this.address = Objects.requireNonNull(address, "address");
        this.terms = Objects.requireNonNull(terms, "terms");
        this.total = Objects.requireNonNull(total, "total");
        this.startedAt = Objects.requireNonNull(startedAt, "startedAt");
    }

    /**
     * Starts a checkout: the customer picks some of the provider's jobs, a date and start time (in Malaysian time),
     * the hours and the helpers, and the address is the one on their profile (RES-3). Whether the provider is free
     * at that time is the provider's schedule to say.
     */
    public static Checkout start(
            ReservationId id,
            CustomerProfile customer,
            ProviderTerms provider,
            Set<String> jobs,
            LocalDate date,
            LocalTime startTime,
            Duration length,
            int helpers,
            HomaValues homa,
            Instant now) {
        requireADateAndAStartTime(date, startTime);
        requireJobsTheProviderOffers(provider, jobs == null ? Set.of() : jobs);
        if (!provider.reservable()) {
            throw new ReservationRuleViolation("This provider cannot be reserved right now");
        }
        if (!provider.cities().contains(customer.address().city())) {
            throw new ReservationRuleViolation("This provider does not serve " + customer.address().city());
        }
        requireHelpersWithinWhatTheProviderCanSend(provider, helpers);
        requireAValidLength(provider, length);
        TimeInterval job = new TimeInterval(
                MalaysiaTime.at(date, startTime), MalaysiaTime.at(date, startTime).plus(length));
        if (Duration.between(now, job.start()).compareTo(provider.minimumNotice()) < 0) {
            throw new ReservationRuleViolation(
                    "This provider needs at least " + provider.minimumNotice().toMinutes() + " minutes of notice");
        }
        ReservationTerms terms = new ReservationTerms(
                provider.hourlyRate(),
                helpers,
                provider.travelFee(),
                provider.acceptancePolicy(),
                provider.minimumNotice(),
                provider.buffer(),
                homa);
        return new Checkout(
                id, customer.id(), provider.id(), jobs, job, customer.address(), terms, terms.total(length), now);
    }

    private static void requireJobsTheProviderOffers(ProviderTerms provider, Set<String> jobs) {
        if (jobs.isEmpty()) {
            throw new ReservationRuleViolation("Choose at least one job");
        }
        Set<String> notOffered = new TreeSet<>(jobs);
        notOffered.removeAll(provider.jobs());
        if (!notOffered.isEmpty()) {
            throw new ReservationRuleViolation("This provider does not offer " + String.join(", ", notOffered));
        }
    }

    private static void requireADateAndAStartTime(LocalDate date, LocalTime startTime) {
        if (date == null) {
            throw new IllegalArgumentException("The date is required");
        }
        if (startTime == null) {
            throw new IllegalArgumentException("The start time is required");
        }
    }

    private static void requireHelpersWithinWhatTheProviderCanSend(ProviderTerms provider, int helpers) {
        if (helpers < 1 || helpers < provider.minimumHelpers()) {
            throw new ReservationRuleViolation(
                    "The fewest helpers this provider sends is " + Math.max(1, provider.minimumHelpers()));
        }
        if (helpers > provider.activeHelpers()) {
            throw new ReservationRuleViolation(
                    "The most helpers this provider can send is " + provider.activeHelpers());
        }
    }

    private static void requireAValidLength(ProviderTerms provider, Duration length) {
        if (length.toNanos() % STEP.toNanos() != 0) {
            throw new ReservationRuleViolation("A reservation lasts a whole number of 15-minute steps");
        }
        if (length.compareTo(provider.minimumDuration()) < 0) {
            throw new ReservationRuleViolation(
                    "This provider takes reservations of at least " + provider.minimumDuration().toMinutes() + " minutes");
        }
    }

    /** Rebuilds a stored checkout. */
    public static Checkout restore(
            ReservationId id,
            CustomerId customerId,
            ProviderId providerId,
            Set<String> jobs,
            TimeInterval job,
            HomeAddress address,
            ReservationTerms terms,
            Money total,
            Instant startedAt) {
        return new Checkout(id, customerId, providerId, jobs, job, address, terms, total, startedAt);
    }

    /** Removes the address and the arrival note, and keeps the city (Compliance: retention). */
    void removeAddress() {
        address = HomeAddress.removed(address.city());
    }

    public ReservationId id() {
        return id;
    }

    public CustomerId customerId() {
        return customerId;
    }

    public ProviderId providerId() {
        return providerId;
    }

    public Set<String> jobs() {
        return jobs;
    }

    public TimeInterval job() {
        return job;
    }

    public HomeAddress address() {
        return address;
    }

    public ReservationTerms terms() {
        return terms;
    }

    public Money total() {
        return total;
    }

    public Instant startedAt() {
        return startedAt;
    }
}
