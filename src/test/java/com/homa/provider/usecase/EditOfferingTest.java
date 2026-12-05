package com.homa.provider.usecase;

import static com.homa.provider.usecase.ProviderWorld.AZMAN;
import static com.homa.provider.usecase.ProviderWorld.GOOGLE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.ProviderTermsChangedIE;
import com.homa.kernel.Money;
import com.homa.provider.domain.AcceptancePolicy;
import com.homa.provider.domain.Offering;
import com.homa.provider.domain.ProviderId;
import com.homa.provider.domain.exception.ProviderRuleViolation;
import com.homa.provider.usecase.dto.EditOfferingRequest;
import com.homa.provider.usecase.dto.SetWorkingHoursRequest;
import com.homa.provider.usecase.exception.OfferingNotSet;
import com.homa.provider.usecase.exception.ProviderNotFound;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class EditOfferingTest {

    private final ProviderWorld world = new ProviderWorld();

    private Offering offeringOf(ProviderId id) {
        return world.offerings.findByProviderId(id).orElseThrow();
    }

    private EditOfferingRequest with(
            String policy, Integer notice, Integer buffer, Integer minimumHelpers, Integer minimumDuration) {
        EditOfferingRequest base = world.kemasHomeOffering();
        return new EditOfferingRequest(
                GOOGLE,
                AZMAN,
                base.jobs(),
                base.tools(),
                base.cities(),
                base.hourlyRateSen(),
                base.travelFeeSen(),
                policy,
                notice,
                buffer,
                minimumHelpers,
                minimumDuration);
    }

    @Test
    @Tag("OFFER-1")
    @Tag("OFFER-2")
    @Tag("OFFER-3")
    @Tag("OFFER-6")
    void theProviderSetsItsOfferingAndKeepsHomasDefaultsForTheRest() {
        ProviderId id = new ProviderId(world.azmanOpensKemasHome().providerId());

        world.offeringEditor.edit(world.kemasHomeOffering());

        Offering offering = offeringOf(id);
        assertThat(offering.jobs()).containsExactlyInAnyOrder("kitchen cleaning", "laundry folding", "bathroom cleaning");
        assertThat(offering.tools()).containsExactly("vacuum cleaner");
        assertThat(offering.cities()).containsExactlyInAnyOrder("Salak Tinggi", "Cyberjaya", "Putrajaya");
        assertThat(offering.hourlyRate()).isEqualTo(Money.ofRinggit(25));
        assertThat(offering.travelFee()).isEqualTo(Money.ofRinggit(20));
        assertThat(offering.policy()).isEqualTo(AcceptancePolicy.REQUEST);
        assertThat(offering.minimumNotice()).isEqualTo(Duration.ofHours(2));
        assertThat(offering.buffer()).isEqualTo(Duration.ofMinutes(30));
        assertThat(offering.minimumHelpers()).isEqualTo(1);
        assertThat(offering.minimumDuration()).isEqualTo(Duration.ofHours(1));
    }

    @Test
    @Tag("OFFER-7")
    @Tag("OFFER-8")
    @Tag("OFFER-9")
    void aProviderSetsItsNoticeBufferAndMinimums() {
        ProviderId id = new ProviderId(world.azmanOpensKemasHome().providerId());

        world.offeringEditor.edit(with("INSTANT", 60, 15, 2, 180));

        Offering offering = offeringOf(id);
        assertThat(offering.policy()).isEqualTo(AcceptancePolicy.INSTANT);
        assertThat(offering.minimumNotice()).isEqualTo(Duration.ofHours(1));
        assertThat(offering.buffer()).isEqualTo(Duration.ofMinutes(15));
        assertThat(offering.minimumHelpers()).isEqualTo(2);
        assertThat(offering.minimumDuration()).isEqualTo(Duration.ofHours(3));
    }

    @Test
    @Tag("OFFER-7")
    void aRequestProviderCannotAskForOneHourOfNoticeAndNothingIsSaved() {
        ProviderId id = new ProviderId(world.azmanOpensKemasHome().providerId());

        assertThatThrownBy(() -> world.offeringEditor.edit(with("REQUEST", 60, null, null, null)))
                .isInstanceOf(ProviderRuleViolation.class);

        assertThat(world.offerings.findByProviderId(id)).isEmpty();
        assertThat(world.events.all()).isEmpty();
    }

    @Test
    @Tag("OFFER-9")
    void aMinimumDurationUnderOneHourIsRefused() {
        world.azmanOpensKemasHome();

        assertThatThrownBy(() -> world.offeringEditor.edit(with("REQUEST", null, null, null, 45)))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("The minimum duration cannot be less than 1 hour");
    }

    @Test
    @Tag("OFFER-1")
    void aJobOutsideHomasPresetsIsRefusedAndNothingIsSaved() {
        ProviderId id = new ProviderId(world.azmanOpensKemasHome().providerId());
        EditOfferingRequest base = world.kemasHomeOffering();
        EditOfferingRequest plumbing = new EditOfferingRequest(
                GOOGLE, AZMAN, Set.of("plumbing"), base.tools(), base.cities(), 2_500, 2_000, "REQUEST", null, null, null, null);

        assertThatThrownBy(() -> world.offeringEditor.edit(plumbing))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("'plumbing' is not one of Homa's job presets");

        assertThat(world.offerings.findByProviderId(id)).isEmpty();
    }

    @Test
    @Tag("OFFER-2")
    void anHourlyRateOfNothingIsRefused() {
        world.azmanOpensKemasHome();
        EditOfferingRequest base = world.kemasHomeOffering();
        EditOfferingRequest free = new EditOfferingRequest(
                GOOGLE, AZMAN, base.jobs(), base.tools(), base.cities(), 0, 2_000, "REQUEST", null, null, null, null);

        assertThatThrownBy(() -> world.offeringEditor.edit(free)).isInstanceOf(ProviderRuleViolation.class);
    }

    @Test
    @Tag("OFFER-2")
    void anUnknownAcceptancePolicyIsRefused() {
        world.azmanOpensKemasHome();

        assertThatThrownBy(() -> world.offeringEditor.edit(with("MAYBE", null, null, null, null)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @Tag("OFFER-2")
    void editingTheOfferingAgainChangesItAndKeepsTheWorkingHours() {
        ProviderId id = world.kemasHomeGoesLive();
        world.workingHoursSetter.set(new SetWorkingHoursRequest(
                GOOGLE, AZMAN, List.of(new SetWorkingHoursRequest.Day("MONDAY", "08:00", "18:00"))));
        EditOfferingRequest base = world.kemasHomeOffering();

        world.offeringEditor.edit(new EditOfferingRequest(
                GOOGLE, AZMAN, base.jobs(), base.tools(), base.cities(), 3_000, 1_500, "INSTANT", 60, null, null, null));

        Offering offering = offeringOf(id);
        assertThat(offering.hourlyRate()).isEqualTo(Money.ofRinggit(30));
        assertThat(offering.travelFee()).isEqualTo(Money.ofRinggit(15));
        assertThat(offering.policy()).isEqualTo(AcceptancePolicy.INSTANT);
        assertThat(offering.workingHours()).isPresent();
    }

    @Test
    @Tag("OFFER-1")
    @Tag("SETUP-3")
    void onlyAnProviderWithAProviderCanEditAnOffering() {
        EditOfferingRequest request = new EditOfferingRequest(
                GOOGLE, "google-stranger", Set.of(), Set.of(), Set.of(), 2_500, 0, "REQUEST", null, null, null, null);

        assertThatThrownBy(() -> world.offeringEditor.edit(request)).isInstanceOf(ProviderNotFound.class);
    }

    @Test
    @Tag("OFFER-1")
    void reservationIsToldEveryTermOfTheOffering() {
        ProviderId id = world.kemasHomeGoesLive();

        world.workingHoursSetter.set(new SetWorkingHoursRequest(
                GOOGLE,
                AZMAN,
                List.of(
                        new SetWorkingHoursRequest.Day("MONDAY", "08:00", "18:00"),
                        new SetWorkingHoursRequest.Day("SATURDAY", "08:30", "13:45"))));

        ProviderTermsChangedIE terms = world.events.last(ProviderTermsChangedIE.class);
        assertThat(terms.providerId()).isEqualTo(id.value());
        assertThat(terms.eventId()).isNotBlank();
        assertThat(terms.occurredAt()).isEqualTo(world.clock.instant());
        assertThat(terms.reservable()).isTrue();
        assertThat(terms.jobs()).containsExactlyInAnyOrder("kitchen cleaning", "laundry folding", "bathroom cleaning");
        assertThat(terms.tools()).containsExactly("vacuum cleaner");
        assertThat(terms.cities()).containsExactlyInAnyOrder("Salak Tinggi", "Cyberjaya", "Putrajaya");
        assertThat(terms.hourlyRate()).isEqualTo(Money.ofRinggit(25));
        assertThat(terms.travelFee()).isEqualTo(Money.ofRinggit(20));
        assertThat(terms.acceptancePolicy()).isEqualTo("REQUEST");
        assertThat(terms.minimumNoticeMinutes()).isEqualTo(120);
        assertThat(terms.bufferMinutes()).isEqualTo(30);
        assertThat(terms.minimumHelpers()).isEqualTo(1);
        assertThat(terms.minimumDurationMinutes()).isEqualTo(60);
        assertThat(terms.activeHelperCount()).isEqualTo(1);
        assertThat(terms.workingHours())
                .containsExactly(
                        new ProviderTermsChangedIE.WorkingDay("MONDAY", "08:00", "18:00"),
                        new ProviderTermsChangedIE.WorkingDay("SATURDAY", "08:30", "13:45"));
    }

    @Test
    @Tag("OFFER-1")
    void settingTheOfferingTellsReservationTheTermsByItself() {
        ProviderId id = world.kemasHomeGoesLive();

        assertThat(world.events.of(ProviderTermsChangedIE.class)).hasSize(1);
        ProviderTermsChangedIE terms = world.events.last(ProviderTermsChangedIE.class);
        assertThat(terms.providerId()).isEqualTo(id.value());
        assertThat(terms.reservable()).isTrue();
        assertThat(terms.hourlyRate()).isEqualTo(Money.ofRinggit(25));
        assertThat(terms.workingHours()).isEmpty();
    }

    @Test
    @Tag("OFFER-4")
    void theProviderWorksMondayToSaturdayEightToSix() {
        ProviderId id = world.kemasHomeGoesLive();

        world.workingHoursSetter.set(new SetWorkingHoursRequest(
                GOOGLE,
                AZMAN,
                List.of(
                        new SetWorkingHoursRequest.Day("MONDAY", "08:00", "18:00"),
                        new SetWorkingHoursRequest.Day("TUESDAY", "08:00", "18:00"))));

        assertThat(offeringOf(id).workingHours().orElseThrow().days())
                .extracting("day", "from", "to")
                .containsExactly(
                        Tuple.tuple(DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(18, 0)),
                        Tuple.tuple(DayOfWeek.TUESDAY, LocalTime.of(8, 0), LocalTime.of(18, 0)));
    }

    @Test
    @Tag("OFFER-4")
    void workingHoursNeedTheOfferingFirst() {
        world.azmanOpensKemasHome();

        assertThatThrownBy(() -> world.workingHoursSetter.set(new SetWorkingHoursRequest(
                        GOOGLE, AZMAN, List.of(new SetWorkingHoursRequest.Day("MONDAY", "08:00", "18:00")))))
                .isInstanceOf(OfferingNotSet.class)
                .hasMessage("Set the offering before the working hours");
    }

    @Test
    @Tag("OFFER-4")
    void aDayThatEndsBeforeItStartsIsRefused() {
        world.kemasHomeGoesLive();

        assertThatThrownBy(() -> world.workingHoursSetter.set(new SetWorkingHoursRequest(
                        GOOGLE, AZMAN, List.of(new SetWorkingHoursRequest.Day("MONDAY", "18:00", "08:00")))))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
