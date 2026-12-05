package com.homa.provider.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.Money;
import com.homa.provider.domain.exception.ProviderRuleViolation;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class OfferingTest {

    private final ProviderId providerId = ProviderId.generate();
    private final Presets presets = new Presets(
            Set.of("kitchen cleaning", "laundry folding", "bathroom cleaning", "deep cleaning"),
            Set.of("vacuum cleaner", "mop"),
            Set.of("Salak Tinggi", "Cyberjaya", "Putrajaya", "Shah Alam"));

    private Offering kemasHome() {
        return Offering.start(providerId, Money.ofRinggit(25));
    }

    private static WorkingHours mondayToSaturday() {
        return new WorkingHours(List.of(
                new WorkingDay(DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(18, 0)),
                new WorkingDay(DayOfWeek.TUESDAY, LocalTime.of(8, 0), LocalTime.of(18, 0)),
                new WorkingDay(DayOfWeek.WEDNESDAY, LocalTime.of(8, 0), LocalTime.of(18, 0)),
                new WorkingDay(DayOfWeek.THURSDAY, LocalTime.of(8, 0), LocalTime.of(18, 0)),
                new WorkingDay(DayOfWeek.FRIDAY, LocalTime.of(8, 0), LocalTime.of(18, 0)),
                new WorkingDay(DayOfWeek.SATURDAY, LocalTime.of(8, 0), LocalTime.of(18, 0))));
    }

    @Test
    void aNewOfferingStartsAtHomasDefaults() {
        Offering offering = kemasHome();

        assertThat(offering.providerId()).isEqualTo(providerId);
        assertThat(offering.hourlyRate()).isEqualTo(Money.ofRinggit(25));
        assertThat(offering.travelFee()).isEqualTo(Money.ofSen(0));
        assertThat(offering.policy()).isEqualTo(AcceptancePolicy.REQUEST);
        assertThat(offering.jobs()).isEmpty();
        assertThat(offering.tools()).isEmpty();
        assertThat(offering.cities()).isEmpty();
        assertThat(offering.workingHours()).isEmpty();
    }

    @Test
    @Tag("OFFER-1")
    void kemasHomePicksItsJobsAndCitiesFromHomasPresets() {
        Offering offering = kemasHome();

        offering.choose(
                Set.of("kitchen cleaning", "laundry folding", "bathroom cleaning"),
                Set.of("vacuum cleaner"),
                Set.of("Salak Tinggi", "Cyberjaya", "Putrajaya"),
                presets);

        assertThat(offering.jobs()).containsExactlyInAnyOrder("kitchen cleaning", "laundry folding", "bathroom cleaning");
        assertThat(offering.tools()).containsExactly("vacuum cleaner");
        assertThat(offering.cities()).containsExactlyInAnyOrder("Salak Tinggi", "Cyberjaya", "Putrajaya");
        assertThat(offering.covers("Salak Tinggi")).isTrue();
        assertThat(offering.covers("Shah Alam")).isFalse();
    }

    @Test
    @Tag("OFFER-1")
    void aJobToolOrCityOutsideThePresetsIsRefused() {
        Offering offering = kemasHome();
        Set<String> jobs = Set.of("kitchen cleaning");
        Set<String> tools = Set.of("mop");
        Set<String> cities = Set.of("Cyberjaya");

        assertThatThrownBy(() -> offering.choose(Set.of("plumbing"), tools, cities, presets))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("'plumbing' is not one of Homa's job presets");
        assertThatThrownBy(() -> offering.choose(jobs, Set.of("jackhammer"), cities, presets))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("'jackhammer' is not one of Homa's tool presets");
        assertThatThrownBy(() -> offering.choose(jobs, tools, Set.of("Johor Bahru"), presets))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("'Johor Bahru' is not one of Homa's city presets");
    }

    @Test
    @Tag("OFFER-1")
    void aRefusedChoiceChangesNothing() {
        Offering offering = kemasHome();
        offering.choose(Set.of("kitchen cleaning"), Set.of("mop"), Set.of("Cyberjaya"), presets);

        assertThatThrownBy(() -> offering.choose(Set.of("deep cleaning"), Set.of("mop"), Set.of("Mars"), presets))
                .isInstanceOf(ProviderRuleViolation.class);

        assertThat(offering.jobs()).containsExactly("kitchen cleaning");
        assertThat(offering.cities()).containsExactly("Cyberjaya");
    }

    @Test
    @Tag("OFFER-1")
    void aNewChoiceReplacesTheOldOne() {
        Offering offering = kemasHome();
        offering.choose(Set.of("kitchen cleaning"), Set.of("mop"), Set.of("Cyberjaya"), presets);

        offering.choose(Set.of("deep cleaning"), Set.of(), Set.of("Putrajaya"), presets);

        assertThat(offering.jobs()).containsExactly("deep cleaning");
        assertThat(offering.tools()).isEmpty();
        assertThat(offering.cities()).containsExactly("Putrajaya");
    }

    @Test
    @Tag("OFFER-1")
    void thePresetsAreHeldAsAFixedCopy() {
        Set<String> jobs = new java.util.HashSet<>(Set.of("kitchen cleaning"));
        Presets copy = new Presets(jobs, Set.of(), Set.of());
        jobs.add("plumbing");

        assertThat(copy.jobs()).containsExactly("kitchen cleaning");
        assertThatNullPointerException().isThrownBy(() -> new Presets(null, Set.of(), Set.of())).withMessage("jobs");
        assertThatNullPointerException().isThrownBy(() -> new Presets(Set.of(), null, Set.of())).withMessage("tools");
        assertThatNullPointerException().isThrownBy(() -> new Presets(Set.of(), Set.of(), null)).withMessage("cities");
    }

    @Test
    @Tag("OFFER-2")
    void kemasHomeSetsTwentyFiveRinggitPerHelperPerHour() {
        Offering offering = kemasHome();

        offering.setHourlyRate(Money.ofRinggit(30));
        assertThat(offering.hourlyRate()).isEqualTo(Money.ofRinggit(30));

        offering.setHourlyRate(Money.ofSen(1));
        assertThat(offering.hourlyRate()).isEqualTo(Money.ofSen(1));
    }

    @Test
    @Tag("OFFER-2")
    void anHourlyRateOfNothingIsRefused() {
        Offering offering = kemasHome();

        assertThatThrownBy(() -> offering.setHourlyRate(Money.ofSen(0)))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("The hourly rate must be more than nothing");
        assertThatThrownBy(() -> Offering.start(providerId, Money.ofSen(0))).isInstanceOf(ProviderRuleViolation.class);
        assertThat(offering.hourlyRate()).isEqualTo(Money.ofRinggit(25));
        assertThatNullPointerException().isThrownBy(() -> offering.setHourlyRate(null)).withMessage("hourlyRate");
    }

    @Test
    @Tag("OFFER-3")
    void kemasHomeSetsATwentyRinggitTravelFeeForEveryJob() {
        Offering offering = kemasHome();

        offering.setTravelFee(Money.ofRinggit(20));
        assertThat(offering.travelFee()).isEqualTo(Money.ofRinggit(20));

        offering.setTravelFee(Money.ofSen(0));
        assertThat(offering.travelFee()).isEqualTo(Money.ofSen(0));
        assertThatNullPointerException().isThrownBy(() -> offering.setTravelFee(null)).withMessage("travelFee");
    }

    @Test
    @Tag("OFFER-4")
    void kemasHomeWorksMondayToSaturdayEightToSix() {
        Offering offering = kemasHome();

        offering.setWorkingHours(mondayToSaturday());

        assertThat(offering.workingHours()).contains(mondayToSaturday());
        assertThat(offering.workingHours().orElseThrow().days()).hasSize(6);
        assertThatNullPointerException().isThrownBy(() -> offering.setWorkingHours(null)).withMessage("workingHours");
    }

    @Test
    @Tag("OFFER-4")
    void aWorkingDayEndsAfterItStarts() {
        LocalTime eight = LocalTime.of(8, 0);

        assertThat(new WorkingDay(DayOfWeek.MONDAY, eight, eight.plusMinutes(1)).to()).isEqualTo(eight.plusMinutes(1));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new WorkingDay(DayOfWeek.MONDAY, eight, eight))
                .withMessage("A working day must end after it starts");
        assertThatIllegalArgumentException().isThrownBy(() -> new WorkingDay(DayOfWeek.MONDAY, eight, eight.minusHours(1)));
        assertThatNullPointerException().isThrownBy(() -> new WorkingDay(null, eight, eight.plusHours(1))).withMessage("day");
        assertThatNullPointerException()
                .isThrownBy(() -> new WorkingDay(DayOfWeek.MONDAY, null, eight))
                .withMessage("from");
        assertThatNullPointerException()
                .isThrownBy(() -> new WorkingDay(DayOfWeek.MONDAY, eight, null))
                .withMessage("to");
    }

    @Test
    @Tag("OFFER-4")
    void workingHoursNeedAtLeastOneDayAndEachDayOnlyOnce() {
        WorkingDay monday = new WorkingDay(DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(12, 0));
        WorkingDay mondayAfternoon = new WorkingDay(DayOfWeek.MONDAY, LocalTime.of(14, 0), LocalTime.of(18, 0));

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new WorkingHours(List.of()))
                .withMessage("A provider works at least one day");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new WorkingHours(List.of(monday, mondayAfternoon)))
                .withMessage("A day can be listed only once: MONDAY");
        assertThatNullPointerException().isThrownBy(() -> new WorkingHours(null)).withMessage("days");
        assertThat(new WorkingHours(List.of(monday)).days()).containsExactly(monday);
    }

    @Test
    @Tag("OFFER-6")
    void kemasHomeChoosesRequestAndAnInstantProviderChoosesInstant() {
        Offering request = kemasHome();
        request.acceptWith(AcceptancePolicy.REQUEST, Duration.ofHours(2));
        Offering instant = kemasHome();
        instant.acceptWith(AcceptancePolicy.INSTANT, Duration.ofHours(2));

        assertThat(request.policy()).isEqualTo(AcceptancePolicy.REQUEST);
        assertThat(instant.policy()).isEqualTo(AcceptancePolicy.INSTANT);
        assertThatNullPointerException()
                .isThrownBy(() -> request.acceptWith(null, Duration.ofHours(2)))
                .withMessage("policy");
    }

    @Test
    @Tag("OFFER-7")
    void kemasHomeKeepsTwoHoursOfMinimumNoticeByDefault() {
        assertThat(kemasHome().minimumNotice()).isEqualTo(Duration.ofHours(2));
    }

    @Test
    @Tag("OFFER-7")
    void anInstantProviderSetsOneHourOfMinimumNotice() {
        Offering offering = kemasHome();

        offering.acceptWith(AcceptancePolicy.INSTANT, Duration.ofHours(1));

        assertThat(offering.minimumNotice()).isEqualTo(Duration.ofHours(1));
        assertThat(offering.policy()).isEqualTo(AcceptancePolicy.INSTANT);
    }

    @Test
    @Tag("OFFER-7")
    void anInstantProviderCannotSetLessThanOneHourOfNotice() {
        Offering offering = kemasHome();

        assertThatThrownBy(() -> offering.acceptWith(AcceptancePolicy.INSTANT, Duration.ofMinutes(59)))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("The minimum notice for INSTANT is at least 60 minutes");
    }

    @Test
    @Tag("OFFER-7")
    void aRequestProviderCannotSetLessThanTwoHoursOfNotice() {
        Offering offering = kemasHome();

        assertThatThrownBy(() -> offering.acceptWith(AcceptancePolicy.REQUEST, Duration.ofHours(1)))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("The minimum notice for REQUEST is at least 120 minutes");
        assertThatThrownBy(() -> offering.acceptWith(AcceptancePolicy.REQUEST, Duration.ofMinutes(119)))
                .isInstanceOf(ProviderRuleViolation.class);

        offering.acceptWith(AcceptancePolicy.REQUEST, Duration.ofHours(2));
        assertThat(offering.minimumNotice()).isEqualTo(Duration.ofHours(2));
        offering.acceptWith(AcceptancePolicy.REQUEST, Duration.ofHours(6));
        assertThat(offering.minimumNotice()).isEqualTo(Duration.ofHours(6));
    }

    @Test
    @Tag("OFFER-7")
    void aRefusedNoticeLeavesThePolicyAndNoticeAsTheyWere() {
        Offering offering = kemasHome();
        offering.acceptWith(AcceptancePolicy.INSTANT, Duration.ofHours(1));

        assertThatThrownBy(() -> offering.acceptWith(AcceptancePolicy.REQUEST, Duration.ofHours(1)))
                .isInstanceOf(ProviderRuleViolation.class);

        assertThat(offering.policy()).isEqualTo(AcceptancePolicy.INSTANT);
        assertThat(offering.minimumNotice()).isEqualTo(Duration.ofHours(1));
        assertThatNullPointerException()
                .isThrownBy(() -> offering.acceptWith(AcceptancePolicy.INSTANT, null))
                .withMessage("minimumNotice");
    }

    @Test
    @Tag("OFFER-8")
    void kemasHomeKeepsAThirtyMinuteBufferByDefault() {
        assertThat(kemasHome().buffer()).isEqualTo(Duration.ofMinutes(30));
    }

    @Test
    @Tag("OFFER-8")
    void aProviderSetsItsBufferAndCanHaveNone() {
        Offering offering = kemasHome();

        offering.setBuffer(Duration.ofMinutes(45));
        assertThat(offering.buffer()).isEqualTo(Duration.ofMinutes(45));

        offering.setBuffer(Duration.ZERO);
        assertThat(offering.buffer()).isEqualTo(Duration.ZERO);

        assertThatThrownBy(() -> offering.setBuffer(Duration.ofMinutes(-1)))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("The buffer cannot be negative");
        assertThat(offering.buffer()).isEqualTo(Duration.ZERO);
        assertThatNullPointerException().isThrownBy(() -> offering.setBuffer(null)).withMessage("buffer");
    }

    @Test
    @Tag("OFFER-9")
    void aProviderTakesOneHelperAndOneHourByDefault() {
        Offering offering = kemasHome();

        assertThat(offering.minimumHelpers()).isEqualTo(1);
        assertThat(offering.minimumDuration()).isEqualTo(Duration.ofHours(1));
    }

    @Test
    @Tag("OFFER-9")
    void aDeepCleaningProviderTakesTwoHelpersAndThreeHoursAtLeast() {
        Offering offering = kemasHome();

        offering.setMinimums(2, Duration.ofHours(3));

        assertThat(offering.minimumHelpers()).isEqualTo(2);
        assertThat(offering.minimumDuration()).isEqualTo(Duration.ofHours(3));
    }

    @Test
    @Tag("OFFER-9")
    void theMinimumDurationCannotBeLessThanOneHour() {
        Offering offering = kemasHome();

        offering.setMinimums(1, Duration.ofHours(1));
        assertThat(offering.minimumDuration()).isEqualTo(Duration.ofHours(1));

        assertThatThrownBy(() -> offering.setMinimums(1, Duration.ofMinutes(59)))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("The minimum duration cannot be less than 1 hour");
        assertThatNullPointerException().isThrownBy(() -> offering.setMinimums(1, null)).withMessage("minimumDuration");
    }

    @Test
    @Tag("OFFER-9")
    void aReservationNeedsAtLeastOneHelper() {
        Offering offering = kemasHome();

        assertThatThrownBy(() -> offering.setMinimums(0, Duration.ofHours(1)))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("A reservation needs at least 1 helper");
        offering.setMinimums(1, Duration.ofHours(1));
        assertThat(offering.minimumHelpers()).isEqualTo(1);
    }

    @Test
    @Tag("OFFER-9")
    void aRefusedMinimumChangesNeitherValue() {
        Offering offering = kemasHome();
        offering.setMinimums(2, Duration.ofHours(3));

        assertThatThrownBy(() -> offering.setMinimums(3, Duration.ofMinutes(30))).isInstanceOf(ProviderRuleViolation.class);
        assertThatThrownBy(() -> offering.setMinimums(0, Duration.ofHours(5))).isInstanceOf(ProviderRuleViolation.class);

        assertThat(offering.minimumHelpers()).isEqualTo(2);
        assertThat(offering.minimumDuration()).isEqualTo(Duration.ofHours(3));
    }

    @Test
    void aStoredOfferingComesBackAsItWas() {
        Offering restored = Offering.restore(
                providerId,
                Set.of("kitchen cleaning"),
                Set.of("mop"),
                Set.of("Cyberjaya"),
                Money.ofRinggit(25),
                Money.ofRinggit(20),
                mondayToSaturday(),
                AcceptancePolicy.INSTANT,
                Duration.ofHours(1),
                Duration.ofMinutes(15),
                2,
                Duration.ofHours(3));

        assertThat(restored.providerId()).isEqualTo(providerId);
        assertThat(restored.jobs()).containsExactly("kitchen cleaning");
        assertThat(restored.tools()).containsExactly("mop");
        assertThat(restored.cities()).containsExactly("Cyberjaya");
        assertThat(restored.hourlyRate()).isEqualTo(Money.ofRinggit(25));
        assertThat(restored.travelFee()).isEqualTo(Money.ofRinggit(20));
        assertThat(restored.workingHours()).contains(mondayToSaturday());
        assertThat(restored.policy()).isEqualTo(AcceptancePolicy.INSTANT);
        assertThat(restored.minimumNotice()).isEqualTo(Duration.ofHours(1));
        assertThat(restored.buffer()).isEqualTo(Duration.ofMinutes(15));
        assertThat(restored.minimumHelpers()).isEqualTo(2);
        assertThat(restored.minimumDuration()).isEqualTo(Duration.ofHours(3));
    }

    @Test
    void anOfferingBelongsToAProvider() {
        assertThatNullPointerException()
                .isThrownBy(() -> Offering.start(null, Money.ofRinggit(25)))
                .withMessage("providerId");
    }
}
