package com.homa.provider.usecase;

import static com.homa.provider.usecase.ProviderWorld.AZMAN;
import static com.homa.provider.usecase.ProviderWorld.GOOGLE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.ProviderTermsChangedIE;
import com.homa.ie.events.ReservationCompletedIE;
import com.homa.ie.events.ReservationEndedIE;
import com.homa.ie.events.ReservationRequestedIE;
import com.homa.kernel.Money;
import com.homa.provider.domain.ProviderId;
import com.homa.provider.domain.exception.ProviderRuleViolation;
import com.homa.provider.usecase.dto.CloseAccountRequest;
import com.homa.provider.usecase.exception.ProviderNotFound;
import java.time.Instant;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Kemas Home cannot close while Aisyah's Saturday reservation is open (SETUP-8). */
class CloseAccountTest {

    private static final Instant AT = Instant.parse("2026-12-07T12:00:00Z");

    private final ProviderWorld world = new ProviderWorld();

    private void close() {
        world.closer.close(new CloseAccountRequest(GOOGLE, AZMAN));
    }

    private void theCustomersSaturdayReservationIsMade(ProviderId kemasHome, String reservationId) {
        world.reservationRequested.handle(new ReservationRequestedIE(
                "e-" + reservationId, AT, reservationId, "aisyah-1", "GOOGLE:google-customer", kemasHome.value(),
                "GOOGLE:google-provider", AT, AT, AT));
    }

    private void theCustomersReservationEnds(ProviderId kemasHome, String reservationId) {
        world.reservationEnded.handle(new ReservationEndedIE(
                "end-" + reservationId,
                AT,
                reservationId,
                "aisyah-1",
                kemasHome.value(),
                "CANCELLED",
                "PROVIDER_CANCELLED",
                Money.ofRinggit(220),
                Money.ofSen(0),
                AT,
                true));
    }

    private void theCustomersJobIsCompleted(ProviderId kemasHome, String reservationId) {
        world.reservationCompleted.handle(new ReservationCompletedIE(
                "done-" + reservationId, AT, reservationId, "aisyah-1", "GOOGLE:google-customer", kemasHome.value(),
                "GOOGLE:google-provider", Money.ofRinggit(220), AT));
    }

    @Test
    @Tag("SETUP-8")
    void theProviderWithNoReservationsClosesItsAccountAndCanNoLongerBeReserved() {
        ProviderId kemasHome = world.kemasHomeGoesLive();

        close();

        assertThat(world.providers.findById(kemasHome).orElseThrow().closed()).isTrue();
        ProviderTermsChangedIE told = world.events.last(ProviderTermsChangedIE.class);
        assertThat(told.providerId()).isEqualTo(kemasHome.value());
        assertThat(told.reservable()).isFalse();
    }

    @Test
    @Tag("SETUP-8")
    void theProviderMustCancelTheCustomersSaturdayReservationBeforeItCanClose() {
        ProviderId kemasHome = world.kemasHomeGoesLive();
        theCustomersSaturdayReservationIsMade(kemasHome, "reservation-1");

        assertThatThrownBy(this::close)
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("Cancel or finish your open reservations before you close your account. Open now: 1");

        assertThat(world.providers.findById(kemasHome).orElseThrow().closed()).isFalse();
        assertThat(world.providers.findById(kemasHome).orElseThrow().reservable()).isTrue();
    }

    @Test
    @Tag("SETUP-8")
    void theProviderClosesOnceItCancelledTheReservation() {
        ProviderId kemasHome = world.kemasHomeGoesLive();
        theCustomersSaturdayReservationIsMade(kemasHome, "reservation-1");
        theCustomersReservationEnds(kemasHome, "reservation-1");

        close();

        assertThat(world.providers.findById(kemasHome).orElseThrow().closed()).isTrue();
    }

    @Test
    @Tag("SETUP-8")
    void theProviderClosesOnceItCompletedTheJob() {
        ProviderId kemasHome = world.kemasHomeGoesLive();
        theCustomersSaturdayReservationIsMade(kemasHome, "reservation-1");
        theCustomersJobIsCompleted(kemasHome, "reservation-1");

        close();

        assertThat(world.providers.findById(kemasHome).orElseThrow().closed()).isTrue();
    }

    @Test
    @Tag("SETUP-8")
    void everyOpenReservationCountsAndOnlyTheProvidersOwn() {
        ProviderId kemasHome = world.kemasHomeGoesLive();
        theCustomersSaturdayReservationIsMade(kemasHome, "reservation-1");
        theCustomersSaturdayReservationIsMade(kemasHome, "reservation-2");
        theCustomersSaturdayReservationIsMade(new ProviderId("someone-else"), "reservation-3");
        theCustomersReservationEnds(kemasHome, "reservation-1");

        assertThatThrownBy(this::close).hasMessage(
                "Cancel or finish your open reservations before you close your account. Open now: 1");
    }

    @Test
    @Tag("SETUP-8")
    void aReservationToldEndedBeforeItWasToldMadeDoesNotKeepTheProviderOpen() {
        ProviderId kemasHome = world.kemasHomeGoesLive();
        theCustomersReservationEnds(kemasHome, "reservation-1");
        theCustomersSaturdayReservationIsMade(kemasHome, "reservation-1");

        close();

        assertThat(world.providers.findById(kemasHome).orElseThrow().closed()).isTrue();
    }

    @Test
    @Tag("SETUP-8")
    void aReservationToldMadeTwiceCountsOnce() {
        ProviderId kemasHome = world.kemasHomeGoesLive();
        theCustomersSaturdayReservationIsMade(kemasHome, "reservation-1");
        theCustomersSaturdayReservationIsMade(kemasHome, "reservation-1");
        theCustomersReservationEnds(kemasHome, "reservation-1");

        close();

        assertThat(world.providers.findById(kemasHome).orElseThrow().closed()).isTrue();
    }

    @Test
    @Tag("SETUP-8")
    void aClosedAccountCannotBeClosedAgainAndAPersonWithNoProviderHasNothingToClose() {
        world.kemasHomeGoesLive();
        close();

        assertThatThrownBy(this::close).hasMessage("This provider is already closed");
        assertThatThrownBy(() -> world.closer.close(new CloseAccountRequest(GOOGLE, "google-nobody")))
                .isInstanceOf(ProviderNotFound.class);
    }
}
