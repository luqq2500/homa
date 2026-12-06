package com.homa.provider.domain;

import static com.homa.provider.domain.ProviderFixtures.PRESETS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.Money;
import com.homa.provider.domain.exception.RuleViolation;
import java.time.Duration;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class OfferingTest {

    /** Kemas Home's offering: RM25 per helper per hour, RM20 travel, Request, with Siti and Nurul active. */
    private static Offering.Builder kemasHome() {
        return Offering.choosing(PRESETS, 2)
                .jobs(Set.of("kitchen cleaning", "laundry folding", "bathroom cleaning"))
                .cities(Set.of("Salak Tinggi", "Cyberjaya", "Putrajaya"))
                .hourlyRate(Money.ofSen(2500))
                .travelFee(Money.ofSen(2000))
                .policy(AcceptancePolicy.REQUEST);
    }

    private static void assertRefused(String rule, Runnable build) {
        assertThatThrownBy(build::run).isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo(rule));
    }

    @Test
    @Tag("OFR-1")
    void choosesJobsToolsAndCitiesOnlyFromHomaPresets() {
        Offering offering = kemasHome().tools(Set.of("vacuum")).build();

        assertThat(offering.jobs()).containsExactlyInAnyOrder("kitchen cleaning", "laundry folding", "bathroom cleaning");
        assertThat(offering.tools()).containsExactly("vacuum");
        assertThat(offering.cities()).containsExactlyInAnyOrder("Salak Tinggi", "Cyberjaya", "Putrajaya");

        assertRefused("OFR-1", () -> kemasHome().jobs(Set.of("window cleaning")).build());
        assertRefused("OFR-1", () -> kemasHome().tools(Set.of("jetpack")).build());
        assertRefused("OFR-1", () -> kemasHome().cities(Set.of("Penang")).build());
    }

    @Test
    @Tag("OFR-3")
    void setsOneHourlyRatePerHelper() {
        assertThat(kemasHome().build().hourlyRate()).isEqualTo(Money.ofSen(2500));
        assertThat(kemasHome().hourlyRate(Money.ofSen(0)).build().hourlyRate()).isEqualTo(Money.ofSen(0));
        assertRefused("OFR-3", () -> kemasHome().hourlyRate(Money.ofSen(-1)).build());
        assertRefused("OFR-3", () -> kemasHome().hourlyRate(null).build());
    }

    @Test
    @Tag("OFR-4")
    void setsOneFlatTravelFee() {
        assertThat(kemasHome().build().travelFee()).isEqualTo(Money.ofSen(2000));
        assertThat(kemasHome().travelFee(Money.ofSen(0)).build().travelFee()).isEqualTo(Money.ofSen(0));
        assertRefused("OFR-4", () -> kemasHome().travelFee(Money.ofSen(-1)).build());
    }

    @Test
    @Tag("OFR-4")
    void aProviderThatSetsNoTravelFeeChargesNone() {
        Offering offering = Offering.choosing(PRESETS, 1).hourlyRate(Money.ofSen(2500)).policy(AcceptancePolicy.INSTANT).build();

        assertThat(offering.travelFee()).isEqualTo(Money.ofSen(0));
    }

    @Test
    @Tag("OFR-5")
    void choosesInstantOrRequest() {
        assertThat(kemasHome().build().policy()).isEqualTo(AcceptancePolicy.REQUEST);
        assertThat(kemasHome().policy(AcceptancePolicy.INSTANT).build().policy()).isEqualTo(AcceptancePolicy.INSTANT);
        assertRefused("OFR-5", () -> kemasHome().policy(null).build());
    }

    @Test
    @Tag("OFR-6")
    void minimumNoticeDefaultsToTwoHours() {
        assertThat(kemasHome().build().minimumNotice()).isEqualTo(Duration.ofHours(2));
        assertThat(kemasHome().policy(AcceptancePolicy.INSTANT).build().minimumNotice()).isEqualTo(Duration.ofHours(2));
    }

    @Test
    @Tag("OFR-6")
    void instantMinimumNoticeCannotBeBelowOneHour() {
        Offering.Builder instant = kemasHome().policy(AcceptancePolicy.INSTANT);

        assertThat(instant.minimumNotice(Duration.ofHours(1)).build().minimumNotice()).isEqualTo(Duration.ofHours(1));
        assertRefused("OFR-6", () -> instant.minimumNotice(Duration.ofMinutes(59)).build());
    }

    @Test
    @Tag("OFR-6")
    void requestMinimumNoticeCannotBeBelowTwoHours() {
        Offering.Builder request = kemasHome().policy(AcceptancePolicy.REQUEST);

        assertThat(request.minimumNotice(Duration.ofHours(2)).build().minimumNotice()).isEqualTo(Duration.ofHours(2));
        assertRefused("OFR-6", () -> request.minimumNotice(Duration.ofMinutes(119)).build());
        assertRefused("OFR-6", () -> request.minimumNotice(Duration.ofHours(1)).build());
    }

    @Test
    @Tag("OFR-7")
    void minimumsDefaultToOneHelperAndOneHour() {
        Offering offering = kemasHome().build();

        assertThat(offering.minimumHelpers()).isEqualTo(1);
        assertThat(offering.minimumDuration()).isEqualTo(Duration.ofHours(1));
    }

    @Test
    @Tag("OFR-7")
    void aDeepCleaningProviderSetsAtLeastTwoHelpersAndThreeHours() {
        Offering offering = kemasHome().minimumHelpers(2).minimumDuration(Duration.ofHours(3)).build();

        assertThat(offering.minimumHelpers()).isEqualTo(2);
        assertThat(offering.minimumDuration()).isEqualTo(Duration.ofHours(3));
    }

    @Test
    @Tag("OFR-7")
    void minimumDurationCannotBeBelowOneHour() {
        assertRefused("OFR-7", () -> kemasHome().minimumDuration(Duration.ofMinutes(59)).build());
        assertThat(kemasHome().minimumDuration(Duration.ofHours(1)).build().minimumDuration()).isEqualTo(Duration.ofHours(1));
    }

    @Test
    @Tag("OFR-7")
    void minimumHelpersCannotBeBelowOne() {
        assertRefused("OFR-7", () -> kemasHome().minimumHelpers(0).build());
    }

    @Test
    @Tag("OFR-8")
    void minimumHelpersCannotExceedActiveHelpers() {
        // With Siti and Nurul active, Kemas Home can set a minimum of 1 or 2 helpers, not 3.
        assertThat(kemasHome().minimumHelpers(1).build().minimumHelpers()).isEqualTo(1);
        assertThat(kemasHome().minimumHelpers(2).build().minimumHelpers()).isEqualTo(2);
        assertRefused("OFR-8", () -> kemasHome().minimumHelpers(3).build());
    }

    @Test
    @Tag("OFR-1")
    void anOfferingKeepsItsOwnCopyOfTheChoices() {
        Offering offering = kemasHome().build();

        assertThatThrownBy(() -> offering.jobs().add("x")).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> offering.tools().add("x")).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> offering.cities().add("x")).isInstanceOf(UnsupportedOperationException.class);
    }
}
