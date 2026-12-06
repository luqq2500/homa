package com.homa.provider.domain;

import com.homa.kernel.Money;
import com.homa.provider.domain.exception.RuleViolation;
import java.time.Duration;
import java.util.Set;

/** What a provider does and what it costs: the terms customers see on its page (F3). */
public record Offering(
        Set<String> jobs,
        Set<String> tools,
        Set<String> cities,
        Money hourlyRate,
        Money travelFee,
        AcceptancePolicy policy,
        Duration minimumNotice,
        int minimumHelpers,
        Duration minimumDuration) {

    public static final Duration DEFAULT_MINIMUM_NOTICE = Duration.ofHours(2);
    public static final int DEFAULT_MINIMUM_HELPERS = 1;
    public static final Duration DEFAULT_MINIMUM_DURATION = Duration.ofHours(1);

    public Offering {
        jobs = Set.copyOf(jobs);
        tools = Set.copyOf(tools);
        cities = Set.copyOf(cities);
    }

    /** Starts from Homa's defaults: 2 hours' notice, 1 helper, 1 hour, and no travel fee. */
    public static Builder choosing(Presets presets, int activeHelpers) {
        return new Builder(presets, activeHelpers);
    }

    public static final class Builder {
        private final Presets presets;
        private final int activeHelpers;
        private Set<String> jobs = Set.of();
        private Set<String> tools = Set.of();
        private Set<String> cities = Set.of();
        private Money hourlyRate;
        private Money travelFee = Money.ofSen(0);
        private AcceptancePolicy policy;
        private Duration minimumNotice = DEFAULT_MINIMUM_NOTICE;
        private int minimumHelpers = DEFAULT_MINIMUM_HELPERS;
        private Duration minimumDuration = DEFAULT_MINIMUM_DURATION;

        private Builder(Presets presets, int activeHelpers) {
            this.presets = presets;
            this.activeHelpers = activeHelpers;
        }

        public Builder jobs(Set<String> jobs) {
            this.jobs = jobs;
            return this;
        }

        public Builder tools(Set<String> tools) {
            this.tools = tools;
            return this;
        }

        public Builder cities(Set<String> cities) {
            this.cities = cities;
            return this;
        }

        public Builder hourlyRate(Money hourlyRate) {
            this.hourlyRate = hourlyRate;
            return this;
        }

        public Builder travelFee(Money travelFee) {
            this.travelFee = travelFee;
            return this;
        }

        public Builder policy(AcceptancePolicy policy) {
            this.policy = policy;
            return this;
        }

        public Builder minimumNotice(Duration minimumNotice) {
            this.minimumNotice = minimumNotice;
            return this;
        }

        public Builder minimumHelpers(int minimumHelpers) {
            this.minimumHelpers = minimumHelpers;
            return this;
        }

        public Builder minimumDuration(Duration minimumDuration) {
            this.minimumDuration = minimumDuration;
            return this;
        }

        public Offering build() {
            requireOnly("OFR-1", "jobs", jobs, presets.jobs());
            requireOnly("OFR-1", "tools", tools, presets.tools());
            requireOnly("OFR-1", "cities", cities, presets.cities());
            requirePricesAndPolicy();
            requireMinimums();
            return new Offering(jobs, tools, cities, hourlyRate, travelFee, policy, minimumNotice, minimumHelpers, minimumDuration);
        }

        private void requirePricesAndPolicy() {
            if (hourlyRate == null || hourlyRate.sen() < 0) {
                throw new RuleViolation("OFR-3", "A provider sets one hourly rate per helper");
            }
            if (travelFee.sen() < 0) {
                throw new RuleViolation("OFR-4", "A travel fee can't be negative");
            }
            if (policy == null) {
                throw new RuleViolation("OFR-5", "A provider chooses Instant or Request");
            }
        }

        private void requireMinimums() {
            if (minimumNotice.compareTo(policy.lowestMinimumNotice()) < 0) {
                throw new RuleViolation("OFR-6", "The minimum notice for " + policy + " is at least " + policy.lowestMinimumNotice());
            }
            if (minimumHelpers < 1) {
                throw new RuleViolation("OFR-7", "A reservation needs at least 1 helper");
            }
            if (minimumDuration.compareTo(DEFAULT_MINIMUM_DURATION) < 0) {
                throw new RuleViolation("OFR-7", "The minimum duration can't be less than 1 hour");
            }
            if (minimumHelpers > activeHelpers) {
                throw new RuleViolation("OFR-8", "The minimum helpers can't exceed the " + activeHelpers + " active helpers");
            }
        }

        private static void requireOnly(String rule, String what, Set<String> chosen, Set<String> allowed) {
            if (!allowed.containsAll(chosen)) {
                throw new RuleViolation(rule, "Choose " + what + " only from Homa's presets");
            }
        }
    }
}
