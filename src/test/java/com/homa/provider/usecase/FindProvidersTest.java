package com.homa.provider.usecase;

import static com.homa.provider.usecase.ProviderWorld.AZMAN;
import static com.homa.provider.usecase.ProviderWorld.GOOGLE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.provider.domain.CheckBuilder;
import com.homa.provider.domain.ProviderId;
import com.homa.provider.usecase.dto.ChangePayoutAccountRequest;
import com.homa.provider.usecase.dto.DeactivateHelperRequest;
import com.homa.provider.usecase.dto.EditOfferingRequest;
import com.homa.provider.usecase.dto.FindProvidersRequest;
import com.homa.provider.usecase.dto.FindProvidersResponse;
import com.homa.provider.usecase.dto.OnboardProviderRequest;
import com.homa.provider.usecase.dto.ProviderPageResponse;
import com.homa.provider.usecase.dto.ViewProviderPageRequest;
import com.homa.provider.usecase.exception.ProviderNotFound;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class FindProvidersTest {

    private final ProviderWorld world = new ProviderWorld();

    private FindProvidersResponse findIn(String city) {
        return world.providerFinder.find(new FindProvidersRequest(city));
    }

    @Test
    @Tag("FIND-1")
    void findingProvidersReturnsOnlyReservableProvidersInTheCity() {
        ProviderId kemasHome = world.kemasHomeGoesLive();

        assertThat(findIn("Salak Tinggi").providers())
                .extracting(FindProvidersResponse.Entry::providerId)
                .containsExactly(kemasHome.value());
        assertThat(findIn("Shah Alam").providers()).isEmpty();
    }

    @Test
    @Tag("FIND-1")
    void aProviderThatCannotBeReservedIsNotFound() {
        world.azmanOpensKemasHome();
        world.offeringEditor.edit(world.kemasHomeOffering());
        // No verified bank account and no helper yet.
        assertThat(findIn("Salak Tinggi").providers()).isEmpty();

        world.azmanAddsSiti();
        assertThat(findIn("Salak Tinggi").providers()).isEmpty();

        world.payoutAccountChanger.change(new ChangePayoutAccountRequest(GOOGLE, AZMAN, "maybank"));
        assertThat(findIn("Salak Tinggi").providers()).hasSize(1);
    }

    @Test
    @Tag("FIND-1")
    void aProviderWhoseOnlyHelperIsDeactivatedDisappearsFromTheList() {
        ProviderId kemasHome = world.kemasHomeGoesLive();
        String siti = world.providers.findById(kemasHome).orElseThrow().helpers().get(0).personId().value();

        world.helperDeactivator.deactivate(new DeactivateHelperRequest(GOOGLE, AZMAN, siti));

        assertThat(findIn("Salak Tinggi").providers()).isEmpty();
    }

    @Test
    @Tag("FIND-1")
    void aProviderWithNoOfferingIsNotFoundAnywhere() {
        world.azmanOpensKemasHome();
        world.azmanAddsSiti();
        world.theProviderVerifiesHisBankAccount();

        assertThat(findIn("Salak Tinggi").providers()).isEmpty();
    }

    @Test
    @Tag("FIND-1")
    void everyReservableProviderCoveringTheCityIsListed() {
        ProviderId kemasHome = world.kemasHomeGoesLive();
        world.verification.finished("v-other", CheckBuilder.nurul().build());
        String other = world.onboarder.onboard(new OnboardProviderRequest("APPLE", "apple-nurul", "v-other")).providerId();
        world.verification.finished("v-helper", CheckBuilder.siti().named("Helper").bornOn(java.time.LocalDate.of(1990, 1, 1)).build());
        world.helperAdder.add(new com.homa.provider.usecase.dto.AddHelperRequest("APPLE", "apple-nurul", "v-helper"));
        world.payoutAccountChanger.change(new ChangePayoutAccountRequest("APPLE", "apple-nurul", "bsn"));
        EditOfferingRequest bersih = new EditOfferingRequest(
                "APPLE",
                "apple-nurul",
                Set.of("deep cleaning"),
                Set.of(),
                Set.of("Salak Tinggi"),
                3_000,
                0,
                "INSTANT",
                60,
                null,
                null,
                null);
        world.offeringEditor.edit(bersih);

        assertThat(findIn("Salak Tinggi").providers())
                .extracting(FindProvidersResponse.Entry::providerId)
                .containsExactlyElementsOf(Stream.of(kemasHome.value(), other).sorted().toList());
        assertThat(findIn("Cyberjaya").providers())
                .extracting(FindProvidersResponse.Entry::providerId)
                .containsExactly(kemasHome.value());
    }

    @Test
    @Tag("FIND-1")
    void providersAreListedInAFixedOrder() {
        ProviderId first = world.kemasHomeGoesLive();
        world.verification.finished("v-twin", CheckBuilder.nurul().build());
        String twinId = world.onboarder
                .onboard(new OnboardProviderRequest("APPLE", "apple-twin", "v-twin"))
                .providerId();
        world.verification.finished("v-twin-helper", CheckBuilder.siti().named("Twin Helper").bornOn(java.time.LocalDate.of(1990, 1, 1)).build());
        world.helperAdder.add(new com.homa.provider.usecase.dto.AddHelperRequest("APPLE", "apple-twin", "v-twin-helper"));
        world.payoutAccountChanger.change(new ChangePayoutAccountRequest("APPLE", "apple-twin", "bsn"));
        EditOfferingRequest base = world.kemasHomeOffering();
        world.offeringEditor.edit(new EditOfferingRequest(
                "APPLE", "apple-twin", base.jobs(), base.tools(), base.cities(), 2_500, 2_000, "REQUEST", null, null, null, null));

        assertThat(findIn("Salak Tinggi").providers())
                .extracting(FindProvidersResponse.Entry::providerId)
                .containsExactlyElementsOf(Stream.of(first.value(), twinId).sorted().toList());
    }

    @Test
    @Tag("FIND-2")
    void aListShowsEachProvidersJobsRateTravelFeeAndPolicy() {
        ProviderId kemasHome = world.kemasHomeGoesLive();

        FindProvidersResponse.Entry entry = findIn("Salak Tinggi").providers().get(0);

        assertThat(entry.providerId()).isEqualTo(kemasHome.value());
        assertThat(entry.name()).isEqualTo("Azman");
        assertThat(entry.jobs()).containsExactlyInAnyOrder("kitchen cleaning", "laundry folding", "bathroom cleaning");
        assertThat(entry.hourlyRateSen()).isEqualTo(2_500);
        assertThat(entry.travelFeeSen()).isEqualTo(2_000);
        assertThat(entry.acceptancePolicy()).isEqualTo("REQUEST");
    }

    @Test
    @Tag("FIND-2")
    void providerPageShowsJobsToolsRateTravelFeeAndPolicy() {
        ProviderId kemasHome = world.kemasHomeGoesLive();

        ProviderPageResponse page = world.providerPageViewer.view(new ViewProviderPageRequest(kemasHome.value()));

        assertThat(page.providerId()).isEqualTo(kemasHome.value());
        assertThat(page.name()).isEqualTo("Azman");
        assertThat(page.jobs()).containsExactlyInAnyOrder("kitchen cleaning", "laundry folding", "bathroom cleaning");
        assertThat(page.tools()).containsExactly("vacuum cleaner");
        assertThat(page.hourlyRateSen()).isEqualTo(2_500);
        assertThat(page.travelFeeSen()).isEqualTo(2_000);
        assertThat(page.acceptancePolicy()).isEqualTo("REQUEST");
    }

    @Test
    @Tag("FIND-2")
    void aPageOfAProviderThatCannotBeReservedOrDoesNotExistIsNotFound() {
        ProviderId notLive = new ProviderId(world.azmanOpensKemasHome().providerId());
        world.offeringEditor.edit(world.kemasHomeOffering());

        assertThatThrownBy(() -> world.providerPageViewer.view(new ViewProviderPageRequest(notLive.value())))
                .isInstanceOf(ProviderNotFound.class)
                .hasMessage("There is no such provider");
        assertThatThrownBy(() -> world.providerPageViewer.view(new ViewProviderPageRequest("missing")))
                .isInstanceOf(ProviderNotFound.class);
    }

    @Test
    @Tag("FIND-2")
    void aReservableProviderWithoutAnOfferingHasNoPage() {
        ProviderId id = new ProviderId(world.azmanOpensKemasHome().providerId());
        world.azmanAddsSiti();
        world.theProviderVerifiesHisBankAccount();

        assertThatThrownBy(() -> world.providerPageViewer.view(new ViewProviderPageRequest(id.value())))
                .isInstanceOf(ProviderNotFound.class)
                .hasMessage("There is no such provider");
    }
}
