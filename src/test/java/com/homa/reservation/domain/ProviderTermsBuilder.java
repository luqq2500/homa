package com.homa.reservation.domain;

import com.homa.kernel.Money;
import com.homa.testsupport.SettableClock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

/**
 * Builds the terms of a provider as the tests need them. The default is Kemas Home: it takes Requests, charges RM25 an
 * hour and RM20 for travel, serves Salak Tinggi, Cyberjaya and Putrajaya, wants 2 hours' notice and a 30-minute buffer,
 * has two active helpers, and works Monday to Saturday from 8:00 to 18:00.
 */
public record ProviderTermsBuilder(
        ProviderId id,
        String providerAccount,
        boolean reservable,
        Set<String> jobs,
        Set<String> cities,
        Money hourlyRate,
        Money travelFee,
        AcceptancePolicy policy,
        Duration minimumNotice,
        Duration buffer,
        int minimumHelpers,
        Duration minimumDuration,
        int activeHelpers,
        Instant asOf) {

    public static final ProviderId KEMAS_HOME_ID = new ProviderId("kemas-home");

    public static final List<WorkingDay> MONDAY_TO_SATURDAY = List.of(
            day(DayOfWeek.MONDAY),
            day(DayOfWeek.TUESDAY),
            day(DayOfWeek.WEDNESDAY),
            day(DayOfWeek.THURSDAY),
            day(DayOfWeek.FRIDAY),
            day(DayOfWeek.SATURDAY));

    private static WorkingDay day(DayOfWeek day) {
        return new WorkingDay(day, LocalTime.of(8, 0), LocalTime.of(18, 0));
    }

    public static ProviderTermsBuilder kemasHome() {
        return new ProviderTermsBuilder(
                KEMAS_HOME_ID,
                "GOOGLE:google-azman",
                true,
                Set.of("kitchen cleaning", "laundry folding", "bathroom cleaning"),
                Set.of("Salak Tinggi", "Cyberjaya", "Putrajaya"),
                Money.ofRinggit(25),
                Money.ofRinggit(20),
                AcceptancePolicy.REQUEST,
                Duration.ofHours(2),
                Duration.ofMinutes(30),
                1,
                Duration.ofHours(1),
                2,
                SettableClock.START);
    }

    /** Another provider with the same terms, such as a second one the same customer could have booked. */
    public ProviderTermsBuilder named(String id, String providerAccount) {
        return new ProviderTermsBuilder(new ProviderId(id), providerAccount, reservable, jobs, cities, hourlyRate,
                travelFee, policy, minimumNotice, buffer, minimumHelpers, minimumDuration, activeHelpers, asOf);
    }

    public ProviderTermsBuilder instant() {
        return new ProviderTermsBuilder(id, providerAccount, reservable, jobs, cities, hourlyRate, travelFee,
                AcceptancePolicy.INSTANT, minimumNotice, buffer, minimumHelpers, minimumDuration, activeHelpers, asOf);
    }

    public ProviderTermsBuilder notReservable() {
        return new ProviderTermsBuilder(id, providerAccount, false, jobs, cities, hourlyRate, travelFee, policy,
                minimumNotice, buffer, minimumHelpers, minimumDuration, activeHelpers, asOf);
    }

    public ProviderTermsBuilder rate(Money rate) {
        return new ProviderTermsBuilder(id, providerAccount, reservable, jobs, cities, rate, travelFee, policy,
                minimumNotice, buffer, minimumHelpers, minimumDuration, activeHelpers, asOf);
    }

    public ProviderTermsBuilder serving(String... cities) {
        return new ProviderTermsBuilder(id, providerAccount, reservable, jobs, Set.of(cities), hourlyRate, travelFee,
                policy, minimumNotice, buffer, minimumHelpers, minimumDuration, activeHelpers, asOf);
    }

    public ProviderTermsBuilder minimumNotice(Duration notice) {
        return new ProviderTermsBuilder(id, providerAccount, reservable, jobs, cities, hourlyRate, travelFee, policy,
                notice, buffer, minimumHelpers, minimumDuration, activeHelpers, asOf);
    }

    public ProviderTermsBuilder buffer(Duration buffer) {
        return new ProviderTermsBuilder(id, providerAccount, reservable, jobs, cities, hourlyRate, travelFee, policy,
                minimumNotice, buffer, minimumHelpers, minimumDuration, activeHelpers, asOf);
    }

    public ProviderTermsBuilder minimumHelpers(int helpers) {
        return new ProviderTermsBuilder(id, providerAccount, reservable, jobs, cities, hourlyRate, travelFee, policy,
                minimumNotice, buffer, helpers, minimumDuration, activeHelpers, asOf);
    }

    public ProviderTermsBuilder minimumDuration(Duration duration) {
        return new ProviderTermsBuilder(id, providerAccount, reservable, jobs, cities, hourlyRate, travelFee, policy,
                minimumNotice, buffer, minimumHelpers, duration, activeHelpers, asOf);
    }

    public ProviderTermsBuilder activeHelpers(int helpers) {
        return new ProviderTermsBuilder(id, providerAccount, reservable, jobs, cities, hourlyRate, travelFee, policy,
                minimumNotice, buffer, minimumHelpers, minimumDuration, helpers, asOf);
    }

    public ProviderTermsBuilder asOf(Instant asOf) {
        return new ProviderTermsBuilder(id, providerAccount, reservable, jobs, cities, hourlyRate, travelFee, policy,
                minimumNotice, buffer, minimumHelpers, minimumDuration, activeHelpers, asOf);
    }

    public ProviderTerms build() {
        return new ProviderTerms(id, providerAccount, reservable, jobs, cities, hourlyRate, travelFee, policy,
                minimumNotice, buffer, minimumHelpers, minimumDuration, activeHelpers, asOf);
    }
}
