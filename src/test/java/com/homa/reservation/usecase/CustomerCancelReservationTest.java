package com.homa.reservation.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.ReservationEndedIE;
import com.homa.kernel.Money;
import com.homa.reservation.domain.EndCause;
import com.homa.reservation.domain.ReservationStatus;
import com.homa.reservation.domain.Scenes;
import com.homa.reservation.domain.exception.ReservationRuleViolation;
import com.homa.reservation.usecase.dto.CancelReservationRequest;
import com.homa.reservation.usecase.dto.CancelReservationResponse;
import com.homa.reservation.usecase.exception.ReservationNotFound;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Aisyah cancels Kemas Home's Saturday job, 10:00 to 14:00 for RM220, at different times. */
class CustomerCancelReservationTest {

    private static final Instant WEDNESDAY_10_00 = Scenes.saturdayAt(10, 0).minus(Duration.ofDays(3));
    private static final Instant FRIDAY_22_00 = Scenes.saturdayAt(10, 0).minus(Duration.ofHours(12));
    private static final Instant SUNDAY_14_00 = Scenes.saturdayAt(14, 0).plus(Duration.ofHours(24));

    private final ReservationWorld world = new ReservationWorld();

    private CancelReservationResponse aisyahCancels(String reservationId) {
        return world.cancel.cancel(new CancelReservationRequest(ReservationWorld.AISYAH, reservationId));
    }

    private List<ReservationEndedIE> ended() {
        return world.publisher.published(ReservationEndedIE.class);
    }

    @Test
    @Tag("CHANGE-4")
    void theCustomerCancelsOnWednesdayAndGetsRm220Back() {
        String reservationId = world.aisyahsJobIsReserved();
        world.clockMovesTo(WEDNESDAY_10_00);

        CancelReservationResponse response = aisyahCancels(reservationId);

        assertThat(response.status()).isEqualTo("Cancelled");
        assertThat(response.customerPaysSen()).isZero();
        assertThat(response.customerRefundSen()).isEqualTo(Money.ofRinggit(220).sen());
        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.CANCELLED);
    }

    @Test
    @Tag("CHAT-5")
    void theEventSaysAWednesdayCancellationEndedBeforeTheJobStartedAndAnAfterStartOneDidNot() {
        String early = world.aisyahsJobIsReserved();
        world.clockMovesTo(WEDNESDAY_10_00);
        aisyahCancels(early);

        assertThat(ended()).extracting(ReservationEndedIE::endedBeforeStart).containsExactly(true);
    }

    @Test
    @Tag("CHAT-5")
    void theEventSaysACancellationAt1030EndedAfterTheJobStarted() {
        String reservationId = world.aisyahsJobIsReserved();
        world.clockMovesTo(Scenes.saturdayAt(10, 30));
        aisyahCancels(reservationId);

        assertThat(ended()).extracting(ReservationEndedIE::endedBeforeStart).containsExactly(false);
    }

    @Test
    @Tag("CHANGE-5")
    @Tag("CHANGE-7")
    void cancellationPublishesItsOutcome() {
        String reservationId = world.aisyahsJobIsReserved();
        world.clockMovesTo(FRIDAY_22_00);

        CancelReservationResponse response = aisyahCancels(reservationId);

        assertThat(response.customerPaysSen()).isEqualTo(Money.ofRinggit(50).sen());
        assertThat(response.customerRefundSen()).isEqualTo(Money.ofRinggit(170).sen());
        assertThat(ended()).extracting(ReservationEndedIE::customerRefund).containsExactly(Money.ofRinggit(170));
        assertThat(ended()).extracting(ReservationEndedIE::providerEarning).containsExactly(Money.ofRinggit(50));
    }

    @Test
    @Tag("CHANGE-6")
    void theCustomerStopsTheJobAt1030AndPaysRm70AndGetsRm150Back() {
        String reservationId = world.aisyahsJobIsReserved();
        world.clockMovesTo(Scenes.saturdayAt(10, 30));

        CancelReservationResponse response = aisyahCancels(reservationId);

        assertThat(response.customerPaysSen()).isEqualTo(Money.ofRinggit(70).sen());
        assertThat(response.customerRefundSen()).isEqualTo(Money.ofRinggit(150).sen());
    }

    @Test
    @Tag("CHANGE-7")
    void paymentIsToldAtOnceToRefundRm170AndHoldRm50ForTheProviderUntilTheProtectionWindowEnds() {
        String reservationId = world.aisyahsJobIsReserved();
        world.clockMovesTo(FRIDAY_22_00);

        aisyahCancels(reservationId);

        assertThat(ended()).hasSize(1);
        ReservationEndedIE event = ended().get(0);
        assertThat(event.reservationId()).isEqualTo(reservationId);
        assertThat(event.status()).isEqualTo("CANCELLED");
        assertThat(event.cause()).isEqualTo("CUSTOMER_CANCELLED");
        assertThat(event.customerRefund()).isEqualTo(Money.ofRinggit(170));
        assertThat(event.providerEarning()).isEqualTo(Money.ofRinggit(50));
        assertThat(event.protectionWindowEnd()).isEqualTo(SUNDAY_14_00);
        assertThat(event.occurredAt()).isEqualTo(FRIDAY_22_00);
    }

    @Test
    @Tag("CHANGE-4")
    void cancellingFreesTheTimeOfBothTheCustomerAndTheProvider() {
        String reservationId = world.aisyahsJobIsReserved();
        world.clockMovesTo(WEDNESDAY_10_00);

        aisyahCancels(reservationId);

        assertThat(world.providerSchedules.load(ReservationWorld.KEMAS_HOME).held()).isEmpty();
        assertThat(world.customerSchedules.load(Scenes.aisyah().id()).held()).isEmpty();
        assertThat(world.reservation(reservationId).endCause()).contains(EndCause.CUSTOMER_CANCELLED);
    }

    @Test
    @Tag("CHANGE-4")
    void onlyTheCustomerOfTheReservationCanCancelIt() {
        String reservationId = world.aisyahsJobIsReserved();

        assertThatThrownBy(() -> world.cancel.cancel(new CancelReservationRequest(ReservationWorld.MEI, reservationId)))
                .isInstanceOf(ReservationNotFound.class);
        assertThatThrownBy(() -> world.cancel.cancel(new CancelReservationRequest(ReservationWorld.AZMAN, reservationId)))
                .isInstanceOf(ReservationNotFound.class);
        assertThatThrownBy(() -> aisyahCancels("no-such-reservation")).isInstanceOf(ReservationNotFound.class);
        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(ended()).isEmpty();
    }

    @Test
    @Tag("CHANGE-2")
    void aRequestStillWaitingForAnAnswerIsWithdrawnNotCancelled() {
        String reservationId = world.theCustomerPays();

        assertThatThrownBy(() -> aisyahCancels(reservationId))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("Only a Reserved reservation can be cancelled. This one is Requested");
        assertThat(ended()).isEmpty();
    }

    @Test
    @Tag("CHANGE-4")
    void aCancelledReservationCannotBeCancelledAgainAndItsRefundIsSentOnce() {
        String reservationId = world.aisyahsJobIsReserved();
        world.clockMovesTo(WEDNESDAY_10_00);
        aisyahCancels(reservationId);

        assertThatThrownBy(() -> aisyahCancels(reservationId))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("Only a Reserved reservation can be cancelled. This one is Cancelled");
        assertThat(ended()).hasSize(1);
    }

    @Test
    @Tag("CHANGE-6")
    void aJobThatEndedCannotBeCancelledAnyMore() {
        String reservationId = world.aisyahsJobIsReserved();
        world.clockMovesTo(Scenes.saturdayAt(14, 0));

        assertThatThrownBy(() -> aisyahCancels(reservationId))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("The job has ended, so it can only be marked Completed");
        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.RESERVED);
    }
}
