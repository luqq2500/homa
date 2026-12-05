package com.homa.reservation.domain;

import com.homa.kernel.Money;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Set;

/**
 * What Reservation knows of a provider's terms, as the Provider context last announced them: whether it can be
 * reserved, what it offers and charges, and what it asks of a reservation (OFFER-1 to OFFER-9). {@code providerAccount}
 * is the provider's Google or Apple account, which says who may accept and decline its reservations.
 */
public record ProviderTerms(
        ProviderId id,
        String providerAccount,
        boolean reservable,
        Set<String> jobs,
        Set<String> cities,
        Money hourlyRate,
        Money travelFee,
        AcceptancePolicy acceptancePolicy,
        Duration minimumNotice,
        Duration buffer,
        int minimumHelpers,
        Duration minimumDuration,
        int activeHelpers,
        Instant asOf) {

    public ProviderTerms {
        Objects.requireNonNull(id, "id");
        if (providerAccount == null || providerAccount.isBlank()) {
            throw new IllegalArgumentException("The provider's Google or Apple account is required");
        }
        jobs = Set.copyOf(jobs);
        cities = Set.copyOf(cities);
        Objects.requireNonNull(hourlyRate, "hourlyRate");
        Objects.requireNonNull(travelFee, "travelFee");
        Objects.requireNonNull(acceptancePolicy, "acceptancePolicy");
        Objects.requireNonNull(minimumNotice, "minimumNotice");
        Objects.requireNonNull(buffer, "buffer");
        Objects.requireNonNull(minimumDuration, "minimumDuration");
        Objects.requireNonNull(asOf, "asOf");
    }
}
