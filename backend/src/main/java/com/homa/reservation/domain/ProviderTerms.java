package com.homa.reservation.domain;

import com.homa.kernel.Money;
import java.time.DayOfWeek;
import java.time.Duration;
import java.util.Map;
import java.util.Set;

/** A provider's terms as Reservation knows them from Provider's events: what it offers, what it costs and when it works. */
public record ProviderTerms(
        String providerId,
        boolean reservable,
        Set<String> jobs,
        Set<String> tools,
        Set<String> cities,
        Money hourlyRate,
        Money travelFee,
        AcceptancePolicy policy,
        Duration minimumNotice,
        int minimumHelpers,
        Duration minimumDuration,
        Map<DayOfWeek, DailyHours> workingHours,
        Duration buffer,
        int activeHelpers) {

    public ProviderTerms {
        jobs = Set.copyOf(jobs);
        tools = Set.copyOf(tools);
        cities = Set.copyOf(cities);
        workingHours = Map.copyOf(workingHours);
    }

    public boolean offersAll(Set<String> wanted) {
        return jobs.containsAll(wanted);
    }

    public boolean covers(String city) {
        return cities.contains(city);
    }

    /** Hours Fee + travel fee: rate x hours x helpers + travel fee, with the Hours Fee rounded once (RES-6, RES-26). */
    public Money totalFor(Duration duration, int helpers) {
        return hourlyRate.multipliedBy(duration.toMinutes() * helpers, 60).plus(travelFee);
    }

    /** Base Cancellation Fee: hourly rate x helpers x 1 hour (Definitions). */
    public Money baseCancellationFee(int helpers) {
        return hourlyRate.multipliedBy(helpers, 1);
    }
}
