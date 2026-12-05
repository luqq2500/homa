package com.homa.provider.domain;

import com.homa.kernel.Money;
import com.homa.provider.domain.exception.ProviderRuleViolation;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * What a provider offers and on what terms: its jobs, tools and cities, rate, travel fee, working hours, acceptance
 * policy, minimum notice, buffer, and the fewest helpers and shortest time it takes.
 */
public final class Offering {

    public static final Duration DEFAULT_MINIMUM_NOTICE = Duration.ofHours(2);
    public static final Duration DEFAULT_BUFFER = Duration.ofMinutes(30);
    public static final int DEFAULT_MINIMUM_HELPERS = 1;
    public static final Duration DEFAULT_MINIMUM_DURATION = Duration.ofHours(1);

    private final ProviderId providerId;
    private Set<String> jobs;
    private Set<String> tools;
    private Set<String> cities;
    private Money hourlyRate;
    private Money travelFee;
    private WorkingHours workingHours;
    private AcceptancePolicy policy;
    private Duration minimumNotice;
    private Duration buffer;
    private int minimumHelpers;
    private Duration minimumDuration;

    private Offering(
            ProviderId providerId,
            Set<String> jobs,
            Set<String> tools,
            Set<String> cities,
            Money hourlyRate,
            Money travelFee,
            WorkingHours workingHours,
            AcceptancePolicy policy,
            Duration minimumNotice,
            Duration buffer,
            int minimumHelpers,
            Duration minimumDuration) {
        this.providerId = Objects.requireNonNull(providerId, "providerId");
        this.jobs = Set.copyOf(jobs);
        this.tools = Set.copyOf(tools);
        this.cities = Set.copyOf(cities);
        this.workingHours = workingHours;
        setHourlyRate(hourlyRate);
        setTravelFee(travelFee);
        acceptWith(policy, minimumNotice);
        setBuffer(buffer);
        setMinimums(minimumHelpers, minimumDuration);
    }

    /**
     * A new offering at the defaults: Request, 2 hours' notice, a 30-minute buffer, and a minimum of 1 helper and
     * 1 hour. It offers no jobs, tools or cities yet, has no travel fee and no working hours.
     */
    public static Offering start(ProviderId providerId, Money hourlyRate) {
        return new Offering(
                providerId,
                Set.of(),
                Set.of(),
                Set.of(),
                hourlyRate,
                Money.ofSen(0),
                null,
                AcceptancePolicy.REQUEST,
                DEFAULT_MINIMUM_NOTICE,
                DEFAULT_BUFFER,
                DEFAULT_MINIMUM_HELPERS,
                DEFAULT_MINIMUM_DURATION);
    }

    /** Rebuilds a stored offering. */
    public static Offering restore(
            ProviderId providerId,
            Set<String> jobs,
            Set<String> tools,
            Set<String> cities,
            Money hourlyRate,
            Money travelFee,
            WorkingHours workingHours,
            AcceptancePolicy policy,
            Duration minimumNotice,
            Duration buffer,
            int minimumHelpers,
            Duration minimumDuration) {
        return new Offering(
                providerId,
                jobs,
                tools,
                cities,
                hourlyRate,
                travelFee,
                workingHours,
                policy,
                minimumNotice,
                buffer,
                minimumHelpers,
                minimumDuration);
    }

    /** A provider chooses its jobs, tools and cities from Homa's presets only (OFFER-1). */
    public void choose(Set<String> chosenJobs, Set<String> chosenTools, Set<String> chosenCities, Presets presets) {
        requirePreset("job", chosenJobs, presets.jobs());
        requirePreset("tool", chosenTools, presets.tools());
        requirePreset("city", chosenCities, presets.cities());
        this.jobs = Set.copyOf(chosenJobs);
        this.tools = Set.copyOf(chosenTools);
        this.cities = Set.copyOf(chosenCities);
    }

    private static void requirePreset(String kind, Set<String> chosen, Set<String> presets) {
        for (String item : chosen) {
            if (!presets.contains(item)) {
                throw new ProviderRuleViolation("'" + item + "' is not one of Homa's " + kind + " presets");
            }
        }
    }

    /** One hourly rate per helper (OFFER-2). */
    public void setHourlyRate(Money rate) {
        Objects.requireNonNull(rate, "hourlyRate");
        if (rate.sen() == 0) {
            throw new ProviderRuleViolation("The hourly rate must be more than nothing");
        }
        this.hourlyRate = rate;
    }

    /** One flat travel fee for every job (OFFER-3). */
    public void setTravelFee(Money fee) {
        this.travelFee = Objects.requireNonNull(fee, "travelFee");
    }

    public void setWorkingHours(WorkingHours hours) {
        this.workingHours = Objects.requireNonNull(hours, "workingHours");
    }

    /**
     * The acceptance policy and the minimum notice go together, because the shortest notice depends on the policy:
     * 1 hour for Instant, 2 hours for Request (OFFER-6, OFFER-7).
     */
    public void acceptWith(AcceptancePolicy newPolicy, Duration newMinimumNotice) {
        Objects.requireNonNull(newPolicy, "policy");
        Objects.requireNonNull(newMinimumNotice, "minimumNotice");
        if (newMinimumNotice.compareTo(newPolicy.shortestNotice()) < 0) {
            throw new ProviderRuleViolation("The minimum notice for " + newPolicy + " is at least "
                    + newPolicy.shortestNotice().toMinutes() + " minutes");
        }
        this.policy = newPolicy;
        this.minimumNotice = newMinimumNotice;
    }

    /** The time kept free between two jobs (OFFER-8). */
    public void setBuffer(Duration newBuffer) {
        Objects.requireNonNull(newBuffer, "buffer");
        if (newBuffer.isNegative()) {
            throw new ProviderRuleViolation("The buffer cannot be negative");
        }
        this.buffer = newBuffer;
    }

    /** The fewest helpers and the shortest time a reservation can have. The time is never under 1 hour (OFFER-9). */
    public void setMinimums(int helpers, Duration duration) {
        Objects.requireNonNull(duration, "minimumDuration");
        if (helpers < 1) {
            throw new ProviderRuleViolation("A reservation needs at least 1 helper");
        }
        if (duration.compareTo(DEFAULT_MINIMUM_DURATION) < 0) {
            throw new ProviderRuleViolation("The minimum duration cannot be less than 1 hour");
        }
        this.minimumHelpers = helpers;
        this.minimumDuration = duration;
    }

    public ProviderId providerId() {
        return providerId;
    }

    public Set<String> jobs() {
        return jobs;
    }

    public Set<String> tools() {
        return tools;
    }

    public Set<String> cities() {
        return cities;
    }

    public Money hourlyRate() {
        return hourlyRate;
    }

    public Money travelFee() {
        return travelFee;
    }

    public Optional<WorkingHours> workingHours() {
        return Optional.ofNullable(workingHours);
    }

    public AcceptancePolicy policy() {
        return policy;
    }

    public Duration minimumNotice() {
        return minimumNotice;
    }

    public Duration buffer() {
        return buffer;
    }

    public int minimumHelpers() {
        return minimumHelpers;
    }

    public Duration minimumDuration() {
        return minimumDuration;
    }

    public boolean covers(String city) {
        return cities.contains(city);
    }
}
