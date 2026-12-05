package com.homa.reservation.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.ReservationEndedIE;
import com.homa.kernel.Money;
import com.homa.reservation.domain.EndCause;
import com.homa.reservation.domain.ReservationStatus;
import com.homa.reservation.domain.Scenes;
import com.homa.reservation.domain.exception.ReservationRuleViolation;
import com.homa.reservation.usecase.dto.ProviderCancelReservationRequest;
import com.homa.reservation.usecase.dto.ProviderCancelReservationResponse;
import com.homa.reservation.usecase.exception.ReservationNotFound;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Kemas Home cancels Aisyah's Saturday job, 10:00 to 14:00 for RM220. */
class ProviderCancelReservationTest {

    private static final Instant FRIDAY_20_00 = Scenes.saturdayAt(10, 0).minus(Duration.ofHours(14));

    private final ReservationWorld world = new ReservationWorld();

    private ProviderCancelReservationResponse azmanCancels(String reservationId) {
        return world.providerCancel.cancel(new ProviderCancelReservationRequest(ReservationWorld.AZMAN, reservationId));
    }

    private List<ReservationEndedIE> ended() {
        return world.publisher.published(ReservationEndedIE.class);
    }

    @Test
    @Tag("HANDLE-2")
    void theProviderCancelsOnFridayAt20AndTheCustomerGetsRm220Back() {
        String reservationId = world.aisyahsJobIsReserved();
        world.clockMovesTo(FRIDAY_20_00);

        ProviderCancelReservationResponse response = azmanCancels(reservationId);

        assertThat(response.status()).isEqualTo("Cancelled");
        assertThat(response.customerRefundSen()).isEqualTo(Money.ofRinggit(220).sen());
        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.CANCELLED);
    }

    @Test
    @Tag("HANDLE-2")
    void paymentIsToldToRefundTheCustomerInFullAndTheCancellationIsTheProvidersOwn() {
        String reservationId = world.aisyahsJobIsReserved();
        world.clockMovesTo(FRIDAY_20_00);

        azmanCancels(reservationId);

        assertThat(ended()).hasSize(1);
        ReservationEndedIE event = ended().get(0);
        assertThat(event.status()).isEqualTo("CANCELLED");
        assertThat(event.cause()).isEqualTo("PROVIDER_CANCELLED");
        assertThat(event.customerRefund()).isEqualTo(Money.ofRinggit(220));
        assertThat(event.providerEarning()).isEqualTo(Money.ofSen(0));
        assertThat(world.reservation(reservationId).endCause()).contains(EndCause.PROVIDER_CANCELLED);
    }

    @Test
    @Tag("HANDLE-2")
    void cancellingFreesTheTimeOfBothTheProviderAndTheCustomer() {
        String reservationId = world.aisyahsJobIsReserved();
        world.clockMovesTo(FRIDAY_20_00);

        azmanCancels(reservationId);

        assertThat(world.providerSchedules.load(ReservationWorld.KEMAS_HOME).held()).isEmpty();
        assertThat(world.customerSchedules.load(Scenes.aisyah().id()).held()).isEmpty();
    }

    @Test
    @Tag("HANDLE-2")
    void onlyTheProviderOfTheReservationCanCancelIt() {
        String reservationId = world.aisyahsJobIsReserved();

        assertThatThrownBy(() -> world.providerCancel.cancel(
                        new ProviderCancelReservationRequest(ReservationWorld.AISYAH, reservationId)))
                .isInstanceOf(ReservationNotFound.class);
        assertThatThrownBy(() -> world.providerCancel.cancel(
                        new ProviderCancelReservationRequest("GOOGLE:google-zainab", reservationId)))
                .isInstanceOf(ReservationNotFound.class);
        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(ended()).isEmpty();
    }

    @Test
    @Tag("HANDLE-1")
    void aRequestStillWaitingForAnAnswerIsDeclinedNotCancelled() {
        String reservationId = world.theCustomerPays();

        assertThatThrownBy(() -> azmanCancels(reservationId))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("Only a Reserved reservation can be cancelled. This one is Requested");
        assertThat(ended()).isEmpty();
    }
}
