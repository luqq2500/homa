package com.homa.provider.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.ProviderTermsChangedIE;
import com.homa.kernel.Money;
import com.homa.provider.domain.exception.RuleViolation;
import com.homa.provider.usecase.dto.OfferingsRequest;
import com.homa.provider.usecase.dto.ProviderClosureRequest;
import com.homa.provider.usecase.dto.ProviderPageRequest;
import com.homa.provider.usecase.dto.ProviderPageResponse;
import com.homa.provider.usecase.exception.ProviderNotFound;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class OfferingUseCasesTest {

    private final ProviderWorld world = new ProviderWorld();

    private SetOfferings offeringsSetter() {
        return new SetOfferings(world.providerRepository, world.teamRepository, world.offeringRepository, world.presetCatalogue, world.terms);
    }

    private OfferingsRequest kemasHomeOfferings() {
        return new OfferingsRequest(
                "kemas-home",
                Set.of("kitchen cleaning", "laundry folding"),
                Set.of("vacuum"),
                Set.of("Salak Tinggi", "Cyberjaya", "Putrajaya"),
                Money.ofSen(2500),
                Money.ofSen(2000),
                "REQUEST",
                null,
                null,
                null);
    }

    private ViewProviderPage pageViewer() {
        return new ViewProviderPage(world.providerRepository, world.teamRepository, world.offeringRepository, world.galleryRepository, world.mediaStore);
    }

    @Test
    @Tag("OFR-1")
    @Tag("OFR-3")
    @Tag("OFR-4")
    @Tag("OFR-5")
    @Tag("OFR-6")
    @Tag("OFR-7")
    void changedOfferingsPublishProviderTermsChanged() {
        world.kemasHome();
        world.withSitiAndNurul();

        var response = offeringsSetter().set(kemasHomeOfferings());

        assertThat(response.reservable()).isTrue();
        ProviderTermsChangedIE terms = world.onlyPublished(ProviderTermsChangedIE.class);
        assertThat(terms.providerId()).isEqualTo("kemas-home");
        assertThat(terms.reservable()).isTrue();
        assertThat(terms.jobs()).containsExactlyInAnyOrder("kitchen cleaning", "laundry folding");
        assertThat(terms.tools()).containsExactly("vacuum");
        assertThat(terms.cities()).containsExactlyInAnyOrder("Salak Tinggi", "Cyberjaya", "Putrajaya");
        assertThat(terms.hourlyRate()).isEqualTo(Money.ofSen(2500));
        assertThat(terms.travelFee()).isEqualTo(Money.ofSen(2000));
        assertThat(terms.acceptancePolicy()).isEqualTo("REQUEST");
        assertThat(terms.minimumNoticeMinutes()).isEqualTo(120);
        assertThat(terms.minimumHelpers()).isEqualTo(1);
        assertThat(terms.minimumDurationMinutes()).isEqualTo(60);
        assertThat(terms.bufferMinutes()).isEqualTo(30);
        assertThat(terms.activeHelpers()).isEqualTo(2);
        assertThat(terms.workingHours()).isEmpty();
    }

    @Test
    @Tag("OFR-6")
    @Tag("OFR-7")
    void minimumsAChosenProviderSetsOverrideTheDefaults() {
        world.kemasHome();
        world.withSitiAndNurul();
        OfferingsRequest request = kemasHomeOfferings();

        offeringsSetter().set(new OfferingsRequest(request.providerId(), request.jobs(), request.tools(), request.cities(), request.hourlyRate(),
                request.travelFee(), "INSTANT", 60L, 2, 180L));

        ProviderTermsChangedIE terms = world.onlyPublished(ProviderTermsChangedIE.class);
        assertThat(terms.acceptancePolicy()).isEqualTo("INSTANT");
        assertThat(terms.minimumNoticeMinutes()).isEqualTo(60);
        assertThat(terms.minimumHelpers()).isEqualTo(2);
        assertThat(terms.minimumDurationMinutes()).isEqualTo(180);
    }

    @Test
    @Tag("OFR-1")
    void anOfferingOutsideHomaPresetsIsRefusedAndNothingChanges() {
        world.kemasHome();
        OfferingsRequest request = kemasHomeOfferings();

        assertThatThrownBy(() -> offeringsSetter().set(new OfferingsRequest(request.providerId(), Set.of("window cleaning"), request.tools(),
                        request.cities(), request.hourlyRate(), request.travelFee(), "REQUEST", null, null, null)))
                .isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo("OFR-1"));

        assertThat(world.offerings).isEmpty();
        assertThat(world.events).isEmpty();
    }

    @Test
    @Tag("OFR-5")
    void aProviderThatChoosesNoPolicyIsRefused() {
        world.kemasHome();
        OfferingsRequest request = kemasHomeOfferings();

        assertThatThrownBy(() -> offeringsSetter().set(new OfferingsRequest(request.providerId(), request.jobs(), request.tools(),
                        request.cities(), request.hourlyRate(), request.travelFee(), null, null, null, null)))
                .isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo("OFR-5"));
    }

    @Test
    @Tag("OFR-8")
    void minimumHelpersAboveTheActiveHelpersAreRefused() {
        world.kemasHome();
        world.withSitiAndNurul();
        OfferingsRequest request = kemasHomeOfferings();

        assertThatThrownBy(() -> offeringsSetter().set(new OfferingsRequest(request.providerId(), request.jobs(), request.tools(),
                        request.cities(), request.hourlyRate(), request.travelFee(), "REQUEST", null, 3, null)))
                .isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo("OFR-8"));
    }

    @Test
    @Tag("OFR-1")
    void aProviderThatDoesNotExistSetsNothing() {
        assertThatThrownBy(() -> offeringsSetter().set(kemasHomeOfferings())).isInstanceOf(ProviderNotFound.class);
    }

    @Test
    @Tag("OFR-2")
    void pageShowsJobsToolsRateTravelFeeAndPolicy() {
        // Aisyah sees "RM25 per helper per hour, RM20 travel, Request" on Kemas Home's page.
        world.kemasHome();
        world.withSitiAndNurul();
        offeringsSetter().set(kemasHomeOfferings());

        ProviderPageResponse page = pageViewer().view(new ProviderPageRequest("kemas-home"));

        assertThat(page.providerId()).isEqualTo("kemas-home");
        assertThat(page.reservable()).isTrue();
        assertThat(page.jobs()).containsExactlyInAnyOrder("kitchen cleaning", "laundry folding");
        assertThat(page.tools()).containsExactly("vacuum");
        assertThat(page.cities()).containsExactlyInAnyOrder("Salak Tinggi", "Cyberjaya", "Putrajaya");
        assertThat(page.hourlyRate()).isEqualTo(Money.ofSen(2500));
        assertThat(page.travelFee()).isEqualTo(Money.ofSen(2000));
        assertThat(page.acceptancePolicy()).isEqualTo("REQUEST");
        assertThat(page.minimumNoticeMinutes()).isEqualTo(120);
        assertThat(page.minimumHelpers()).isEqualTo(1);
        assertThat(page.minimumDurationMinutes()).isEqualTo(60);
        assertThat(page.gallery()).isEmpty();
    }

    @Test
    @Tag("OFR-2")
    void aSuspendedProvidersPageIsNotReservable() {
        world.providers.put("kemas-home", world.kemasHome().suspend());
        world.withSitiAndNurul();
        world.withOffering(1);

        assertThat(pageViewer().view(new ProviderPageRequest("kemas-home")).reservable()).isFalse();
    }

    @Test
    @Tag("OFR-2")
    void aProviderWithoutAnOfferingHasNoPageYet() {
        world.kemasHome();

        assertThatThrownBy(() -> pageViewer().view(new ProviderPageRequest("kemas-home"))).isInstanceOf(ProviderNotFound.class);
    }

    @Test
    @Tag("OFR-2")
    @Tag("GAL-2")
    void pageShowsTheGalleryInTheProvidersOrder() {
        world.kemasHome();
        world.withOffering(1);
        world.galleries.put("kemas-home", new com.homa.provider.domain.Gallery(List.of("kitchen", "bathroom")));

        ProviderPageResponse page = pageViewer().view(new ProviderPageRequest("kemas-home"));

        assertThat(page.gallery()).containsExactly(
                new ProviderPageResponse.GalleryPhoto("kitchen", "https://media.homa.test/kitchen"),
                new ProviderPageResponse.GalleryPhoto("bathroom", "https://media.homa.test/bathroom"));
    }

    @Test
    @Tag("PRV-6")
    void noResponseEverContainsAnIdentityNumber() {
        // Aisyah never sees Siti's MyKad number, or Azman's.
        world.kemasHome();
        world.withSitiAndNurul();
        offeringsSetter().set(kemasHomeOfferings());

        String page = pageViewer().view(new ProviderPageRequest("kemas-home")).toString();
        String terms = world.events.toString();

        for (String identityNumber : List.of("850312-14-5551", "970101-14-1234", "000202-14-4321")) {
            assertThat(page).doesNotContain(identityNumber);
            assertThat(terms).doesNotContain(identityNumber);
        }
    }

    @Test
    @Tag("PRV-8")
    void theTermsOfAnUnknownProviderAreNotPublished() {
        assertThatThrownBy(() -> world.terms.publish("nobody")).isInstanceOf(ProviderNotFound.class);
        assertThat(world.events).isEmpty();
    }

    @Test
    @Tag("PRV-10")
    void refusedWhileReadModelShowsOpenReservations() {
        world.kemasHome();
        world.openReservations = 1;
        CloseProvider closer = new CloseProvider(world.providerRepository, world.openReservationsReadModel, world.terms);

        assertThatThrownBy(() -> closer.close(new ProviderClosureRequest("kemas-home")))
                .isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo("PRV-10"));

        assertThat(world.providers.get("kemas-home").closed()).isFalse();
    }

    @Test
    @Tag("PRV-10")
    void closesWhenNothingIsOpenAndTellsReservationItCanNoLongerBeReserved() {
        world.kemasHome();
        world.withSitiAndNurul();
        world.withOffering(1);
        CloseProvider closer = new CloseProvider(world.providerRepository, world.openReservationsReadModel, world.terms);

        var response = closer.close(new ProviderClosureRequest("kemas-home"));

        assertThat(response.closed()).isTrue();
        assertThat(world.providers.get("kemas-home").closed()).isTrue();
        assertThat(world.onlyPublished(ProviderTermsChangedIE.class).reservable()).isFalse();
    }
}
