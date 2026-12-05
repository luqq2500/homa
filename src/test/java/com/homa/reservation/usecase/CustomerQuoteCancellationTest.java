package com.homa.reservation.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.ReservationEndedIE;
import com.homa.kernel.Money;
import com.homa.reservation.domain.EndCause;
import com.homa.reservation.domain.ReservationStatus;
import com.homa.reservation.domain.Scenes;
import com.homa.reservation.domain.exception.ReservationRuleViolation;
import com.homa.reservation.usecase.dto.QuoteCancellationRequest;
import com.homa.reservation.usecase.dto.QuoteCancellationResponse;
import com.homa.reservation.usecase.exception.ReservationNotFound;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class CustomerQuoteCancellationTest {

    private final ReservationWorld world = new ReservationWorld();

    private QuoteCancellationResponse aisyahAsks(String reservationId) {
        return world.quoteCancellation.quote(new QuoteCancellationRequest(ReservationWorld.AISYAH, reservationId));
    }

    @Test
    @Tag("CHANGE-4")
    @Tag("CHANGE-5")
    @Tag("CHANGE-6")
    void aisyahSeesWhatCancellingCostsOnWednesdayOnFridayNightAndDuringTheJob() {
        String reservationId = world.aisyahsJobIsReserved();

        world.clockMovesTo(Scenes.saturdayAt(10, 0).minus(Duration.ofDays(3)));
        QuoteCancellationResponse onWednesday = aisyahAsks(reservationId);
        world.clockMovesTo(Scenes.saturdayAt(10, 0).minus(Duration.ofHours(12)));
        QuoteCancellationResponse onFridayNight = aisyahAsks(reservationId);
        world.clockMovesTo(Scenes.saturdayAt(10, 30));
        QuoteCancellationResponse duringTheJob = aisyahAsks(reservationId);

        assertThat(onWednesday).isEqualTo(new QuoteCancellationResponse(0, Money.ofRinggit(220).sen()));
        assertThat(onFridayNight)
                .isEqualTo(new QuoteCancellationResponse(Money.ofRinggit(50).sen(), Money.ofRinggit(170).sen()));
        assertThat(duringTheJob)
                .isEqualTo(new QuoteCancellationResponse(Money.ofRinggit(70).sen(), Money.ofRinggit(150).sen()));
    }

    @Test
    @Tag("CHANGE-4")
    void askingCancelsNothingAndTellsNoOne() {
        String reservationId = world.aisyahsJobIsReserved();
        world.clockMovesTo(Scenes.saturdayAt(10, 30));

        aisyahAsks(reservationId);

        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(world.publisher.published(ReservationEndedIE.class)).isEmpty();
        assertThat(world.providerSchedules.load(ReservationWorld.KEMAS_HOME).held()).isNotEmpty();
    }

    @Test
    @Tag("CHANGE-4")
    void onlyTheCustomerOfTheReservationCanAsk() {
        String reservationId = world.aisyahsJobIsReserved();

        assertThatThrownBy(() -> world.quoteCancellation.quote(
                        new QuoteCancellationRequest(ReservationWorld.MEI, reservationId)))
                .isInstanceOf(ReservationNotFound.class);
        assertThatThrownBy(() -> world.quoteCancellation.quote(
                        new QuoteCancellationRequest(ReservationWorld.AZMAN, reservationId)))
                .isInstanceOf(ReservationNotFound.class);
    }

    @Test
    @Tag("CHANGE-2")
    void aRequestStillWaitingForAnAnswerHasNoCancellationToQuote() {
        String reservationId = world.aisyahPays();

        assertThatThrownBy(() -> aisyahAsks(reservationId))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("Only a Reserved reservation can be cancelled. This one is Requested");
    }
}
