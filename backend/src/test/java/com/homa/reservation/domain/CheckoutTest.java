package com.homa.reservation.domain;

import static com.homa.reservation.domain.ReservationFixtures.SATURDAY_10_TO_14;
import static com.homa.reservation.domain.ReservationFixtures.VALUES;
import static com.homa.reservation.domain.ReservationFixtures.aisyah;
import static com.homa.reservation.domain.ReservationFixtures.at;
import static com.homa.reservation.domain.ReservationFixtures.kemasHome;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import com.homa.reservation.domain.exception.RuleViolation;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class CheckoutTest {

    private static final Instant MONDAY_19_58 = at(7, 19, 58);

    private static Checkout start(Set<String> jobs, TimeInterval job, int helpers, ProviderCapacity capacity, Instant now, CustomerDetails customer) {
        return Checkout.start("res-1", customer, capacity.terms(), jobs, job, helpers, capacity, now, VALUES);
    }

    private static Checkout start(TimeInterval job, int helpers, Instant now) {
        return start(Set.of("kitchen cleaning"), job, helpers, ProviderCapacity.of(kemasHome()), now, aisyah());
    }

    private static void assertRefused(String rule, Runnable action) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo(rule));
    }

    private static TimeInterval interval(Instant start, Duration length) {
        return new TimeInterval(start, start.plus(length));
    }

    @Test
    @Tag("RES-1")
    void needsAtLeastOneOfTheProvidersJobs() {
        ProviderCapacity capacity = ProviderCapacity.of(kemasHome());

        assertRefused("RES-1", () -> start(Set.of(), SATURDAY_10_TO_14, 2, capacity, MONDAY_19_58, aisyah()));
        assertRefused("RES-1", () -> start(Set.of("window cleaning"), SATURDAY_10_TO_14, 2, capacity, MONDAY_19_58, aisyah()));
        assertRefused("RES-1", () -> start(Set.of("kitchen cleaning", "window cleaning"), SATURDAY_10_TO_14, 2, capacity, MONDAY_19_58, aisyah()));
        assertThat(start(Set.of("kitchen cleaning", "laundry folding"), SATURDAY_10_TO_14, 2, capacity, MONDAY_19_58, aisyah()).jobs())
                .containsExactlyInAnyOrder("kitchen cleaning", "laundry folding");
    }

    @Test
    @Tag("RES-1")
    void refusesAddressInCityTheProviderDoesNotCover() {
        // If Aisyah lived in Shah Alam, she couldn't reserve Kemas Home.
        CustomerDetails shahAlam = new CustomerDetails("aisyah", "Aisyah", "1 Jalan Shah", "Shah Alam", "");

        assertRefused("RES-1", () -> start(Set.of("kitchen cleaning"), SATURDAY_10_TO_14, 2, ProviderCapacity.of(kemasHome()), MONDAY_19_58, shahAlam));
    }

    @Test
    @Tag("SRCH-1")
    void refusesAProviderThatCannotBeReserved() {
        ProviderTerms suspended = new ProviderTerms("kemas-home", false, kemasHome().jobs(), kemasHome().tools(), kemasHome().cities(),
                kemasHome().hourlyRate(), kemasHome().travelFee(), AcceptancePolicy.REQUEST, Duration.ofHours(2), 1, Duration.ofHours(1),
                kemasHome().workingHours(), Duration.ofMinutes(30), 2);

        assertRefused("SRCH-1", () -> start(Set.of("kitchen cleaning"), SATURDAY_10_TO_14, 2, ProviderCapacity.of(suspended), MONDAY_19_58, aisyah()));
    }

    @Test
    @Tag("RES-2")
    void refusesJobTimeOutsideWorkingHours() {
        // Kemas Home works until 18:00: Saturday 16:00 for 4 hours is refused.
        assertRefused("RES-2", () -> start(interval(at(12, 16, 0), Duration.ofHours(4)), 2, MONDAY_19_58));
        assertRefused("RES-2", () -> start(interval(at(12, 7, 45), Duration.ofHours(2)), 1, MONDAY_19_58));
        assertRefused("RES-2", () -> start(interval(at(13, 10, 0), Duration.ofHours(2)), 1, MONDAY_19_58)); // Sunday: no working hours
        assertRefused("RES-2", () -> start(interval(at(12, 17, 0), Duration.ofHours(8)), 1, MONDAY_19_58)); // runs into the night
        assertThat(start(interval(at(12, 8, 0), Duration.ofHours(10)), 1, MONDAY_19_58).jobTime().end()).isEqualTo(at(12, 18, 0));
    }

    @Test
    @Tag("RES-2")
    void refusesJobTimeOverlappingSyncedEvent() {
        // A synced Tuesday 14:00-16:00 appointment: Aisyah can't reserve Tuesday 15:00.
        ProviderCapacity capacity = ProviderCapacity.of(kemasHome()).withBusyBlocks(List.of(new TimeInterval(at(8, 14, 0), at(8, 16, 0))));

        assertRefused("RES-2", () -> start(Set.of("kitchen cleaning"), interval(at(8, 15, 0), Duration.ofHours(1)), 1, capacity, MONDAY_19_58, aisyah()));
        assertRefused("RES-2", () -> start(Set.of("kitchen cleaning"), interval(at(8, 13, 0), Duration.ofHours(2)), 1, capacity, MONDAY_19_58, aisyah()));
        assertThat(start(Set.of("kitchen cleaning"), interval(at(8, 12, 0), Duration.ofHours(2)), 1, capacity, MONDAY_19_58, aisyah())).isNotNull();
        assertThat(start(Set.of("kitchen cleaning"), interval(at(8, 16, 0), Duration.ofHours(1)), 1, capacity, MONDAY_19_58, aisyah())).isNotNull();
    }

    @Test
    @Tag("RES-3")
    void refusesNoticeShorterThanMinimumNotice() {
        // At Saturday 7:00, with 2 hours' notice, the earliest start is 9:00.
        Instant saturday7 = at(12, 7, 0);

        assertRefused("RES-3", () -> start(interval(at(12, 8, 59), Duration.ofHours(1)), 1, saturday7));
        assertThat(start(interval(at(12, 9, 0), Duration.ofHours(1)), 1, saturday7).jobTime().start()).isEqualTo(at(12, 9, 0));
    }

    @Test
    @Tag("RES-4")
    void refusesDurationBelowMinimumDuration() {
        assertRefused("RES-4", () -> start(interval(at(12, 10, 0), Duration.ofMinutes(45)), 1, MONDAY_19_58));
        assertThat(start(interval(at(12, 10, 0), Duration.ofHours(1)), 1, MONDAY_19_58)).isNotNull();
    }

    @Test
    @Tag("RES-4")
    void acceptsOnlyFifteenMinuteSteps() {
        // With a 1-hour minimum, Aisyah can reserve 1h 15m but not 1h 10m.
        assertThat(start(interval(at(12, 10, 0), Duration.ofMinutes(75)), 1, MONDAY_19_58)).isNotNull();
        assertRefused("RES-4", () -> start(interval(at(12, 10, 0), Duration.ofMinutes(70)), 1, MONDAY_19_58));
    }

    @Test
    @Tag("RES-5")
    void refusesFewerHelpersThanMinimumHelpers() {
        ProviderTerms deepCleaning = ReservationFixtures.terms("deep", AcceptancePolicy.REQUEST, 2500, 2000, 2, 2);
        ProviderCapacity capacity = ProviderCapacity.of(deepCleaning);

        assertRefused("RES-5", () -> start(Set.of("kitchen cleaning"), SATURDAY_10_TO_14, 1, capacity, MONDAY_19_58, aisyah()));
        assertThat(start(Set.of("kitchen cleaning"), SATURDAY_10_TO_14, 2, capacity, MONDAY_19_58, aisyah())).isNotNull();
    }

    @Test
    @Tag("RES-5")
    void refusesMoreHelpersThanAreFreeForTheWholeJobTime() {
        ProviderCapacity capacity = ProviderCapacity.of(kemasHome()).claim("other", 1, SATURDAY_10_TO_14);

        assertRefused("RES-5", () -> start(Set.of("kitchen cleaning"), SATURDAY_10_TO_14, 2, capacity, MONDAY_19_58, aisyah()));
        assertThat(start(Set.of("kitchen cleaning"), SATURDAY_10_TO_14, 1, capacity, MONDAY_19_58, aisyah())).isNotNull();
    }

    @Test
    @Tag("RES-6")
    void totalIsRateTimesHoursTimesHelpersPlusTravelFee() {
        // 25 x 4 x 2 + 20 = RM220.
        Checkout checkout = ReservationFixtures.standardCheckout();

        assertThat(checkout.hoursFee()).isEqualTo(Money.ofSen(20000));
        assertThat(checkout.total()).isEqualTo(Money.ofSen(22000));
        assertThat(checkout.baseCancellationFee()).isEqualTo(Money.ofSen(5000));
    }

    @Test
    @Tag("RES-26")
    void aOneAndAQuarterHourJobWithOneHelperTotalsRM51_25() {
        assertThat(start(interval(at(12, 10, 0), Duration.ofMinutes(75)), 1, MONDAY_19_58).total()).isEqualTo(Money.ofSen(5125));
    }

    @Test
    @Tag("RES-8")
    void keepsTermsHomaValuesAndAddressShownAtCheckout() {
        // Aisyah starts checkout at 19:58 at RM25 an hour. Kemas Home raises its rate to RM30 at 19:59: her checkout stays RM220.
        Checkout checkout = ReservationFixtures.standardCheckout();
        ProviderTerms raised = new ProviderTerms("kemas-home", true, kemasHome().jobs(), kemasHome().tools(), kemasHome().cities(),
                Money.ofSen(3000), kemasHome().travelFee(), AcceptancePolicy.REQUEST, Duration.ofHours(2), 1, Duration.ofHours(1),
                kemasHome().workingHours(), Duration.ofMinutes(30), 2);

        assertThat(raised.hourlyRate()).isNotEqualTo(checkout.terms().hourlyRate());
        assertThat(checkout.terms()).isEqualTo(kemasHome());
        assertThat(checkout.total()).isEqualTo(Money.ofSen(22000));
        assertThat(checkout.values()).isEqualTo(HomaValues.current());
        assertThat(checkout.customer().city()).isEqualTo("Salak Tinggi");
        assertThat(checkout.customer().address()).isEqualTo("12 Jalan Salak, Salak Tinggi");
        assertThat(checkout.startedAt()).isEqualTo(MONDAY_19_58);
    }

    @Test
    @Tag("RES-28")
    void refusesJobStartMoreThanThirtyDaysAhead() {
        // Reserving on 1 December, Aisyah can pick a job start up to 31 December.
        Instant firstOfDecember = at(1, 10, 0);

        assertThat(start(interval(at(31, 10, 0), Duration.ofHours(1)), 1, firstOfDecember)).isNotNull();
        assertRefused("RES-28", () -> start(interval(at(31, 10, 15), Duration.ofHours(1)), 1, firstOfDecember));
    }
}
