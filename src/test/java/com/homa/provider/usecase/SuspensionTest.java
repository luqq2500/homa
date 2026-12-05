package com.homa.provider.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.ProviderSuspendedIE;
import com.homa.ie.events.ProviderSuspensionLiftedIE;
import com.homa.ie.events.ProviderTermsChangedIE;
import com.homa.provider.domain.ProviderId;
import com.homa.provider.usecase.exception.ProviderNotFound;
import java.time.Instant;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Support suspends a provider and lifts the suspension: the provider is told, and so is everyone who reserves it. */
class SuspensionTest {

    private static final Instant AT = Instant.parse("2026-12-10T04:00:00Z");

    private final ProviderWorld world = new ProviderWorld();

    private ProviderSuspendedIE suspended(ProviderId provider) {
        return new ProviderSuspendedIE("suspended-" + provider.value(), AT, provider.value(), "Two no-shows");
    }

    private ProviderSuspensionLiftedIE lifted(ProviderId provider) {
        return new ProviderSuspensionLiftedIE("lifted-" + provider.value(), AT, provider.value());
    }

    @Test
    @Tag("REPORT-10")
    void aSuspendedProviderCanNoLongerBeReservedAndReservationIsTold() {
        ProviderId provider = world.kemasHomeGoesLive();

        world.providerSuspended.handle(suspended(provider));

        assertThat(world.providers.findById(provider).orElseThrow().suspended()).isTrue();
        assertThat(world.events.last(ProviderTermsChangedIE.class).reservable()).isFalse();
    }

    @Test
    @Tag("REPORT-10")
    void aProviderIsReservableAgainOnceTheSuspensionIsLifted() {
        ProviderId provider = world.kemasHomeGoesLive();
        world.providerSuspended.handle(suspended(provider));

        world.suspensionLifted.handle(lifted(provider));

        assertThat(world.providers.findById(provider).orElseThrow().suspended()).isFalse();
        assertThat(world.events.last(ProviderTermsChangedIE.class).reservable()).isTrue();
    }

    @Test
    @Tag("REPORT-10")
    void aSuspensionToldTwiceOrALiftingOfNoSuspensionChangesNothing() {
        ProviderId provider = world.kemasHomeGoesLive();
        int announced = world.events.of(ProviderTermsChangedIE.class).size();

        world.suspensionLifted.handle(lifted(provider));
        assertThat(world.events.of(ProviderTermsChangedIE.class)).hasSize(announced);

        world.providerSuspended.handle(suspended(provider));
        world.providerSuspended.handle(suspended(provider));
        assertThat(world.events.of(ProviderTermsChangedIE.class)).hasSize(announced + 1);
        assertThat(world.providers.findById(provider).orElseThrow().suspended()).isTrue();
    }

    @Test
    @Tag("REPORT-10")
    void aProviderThatDoesNotExistCannotBeSuspendedOrLifted() {
        ProviderId nobody = new ProviderId("provider-9");

        assertThatThrownBy(() -> world.providerSuspended.handle(suspended(nobody)))
                .isInstanceOf(ProviderNotFound.class)
                .hasMessage("There is no provider provider-9");
        assertThatThrownBy(() -> world.suspensionLifted.handle(lifted(nobody)))
                .isInstanceOf(ProviderNotFound.class);
    }
}
