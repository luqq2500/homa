package com.homa.reservation.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.ReservationEndedIE;
import com.homa.kernel.Money;
import com.homa.reservation.domain.ReservationStatus;
import com.homa.reservation.domain.Scenes;
import com.homa.reservation.domain.exception.ReservationRuleViolation;
import com.homa.reservation.usecase.dto.AcceptReservationRequest;
import com.homa.reservation.usecase.dto.DeclineReservationRequest;
import com.homa.reservation.usecase.dto.DeclineReservationResponse;
import com.homa.reservation.usecase.exception.ReservationNotFound;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ProviderDeclineReservationTest {

    private final ReservationWorld world = new ReservationWorld();

    private List<ReservationEndedIE> ended() {
        return world.publisher.published(ReservationEndedIE.class);
    }

    @Test
    @Tag("HANDLE-1")
    void theProviderDeclinesTheCustomersRequestAndSheIsRefundedInFull() {
        String reservationId = world.theCustomerPays();

        DeclineReservationResponse response =
                world.decline.decline(new DeclineReservationRequest(ReservationWorld.AZMAN, reservationId));

        assertThat(response.status()).isEqualTo("Declined");
        assertThat(response.customerRefundSen()).isEqualTo(Money.ofRinggit(220).sen());
        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.DECLINED);
        assertThat(world.reservation(reservationId).endedAt()).contains(world.clock.instant());
    }

    @Test
    @Tag("HANDLE-1")
    void paymentIsToldToRefundTheCustomerInFullAndTheProviderEarnsNothing() {
        String reservationId = world.theCustomerPays();

        world.decline.decline(new DeclineReservationRequest(ReservationWorld.AZMAN, reservationId));

        assertThat(ended()).hasSize(1);
        ReservationEndedIE event = ended().get(0);
        assertThat(event.reservationId()).isEqualTo(reservationId);
        assertThat(event.customerId()).isEqualTo(Scenes.aisyah().id().value());
        assertThat(event.providerId()).isEqualTo("kemas-home");
        assertThat(event.status()).isEqualTo("DECLINED");
        assertThat(event.customerRefund()).isEqualTo(Money.ofRinggit(220));
        assertThat(event.providerEarning()).isEqualTo(Money.ofSen(0));
        assertThat(event.occurredAt()).isEqualTo(world.clock.instant());
        assertThat(event.eventId()).isNotBlank();
    }

    @Test
    @Tag("RES-10")
    void aDeclineFreesTheProvidersTimeForAnotherCustomer() {
        String reservationId = world.theCustomerPays();

        world.decline.decline(new DeclineReservationRequest(ReservationWorld.AZMAN, reservationId));

        assertThat(world.providerSchedules.load(ReservationWorld.KEMAS_HOME).held()).isEmpty();
        assertThat(world.startsACheckout(Scenes.mei(), ReservationWorld.KEMAS_HOME, 10, 4, 2)).isNotNull();
    }

    @Test
    @Tag("RES-11")
    void aDeclineFreesTheCustomersTimeToo() {
        String reservationId = world.theCustomerPays();

        world.decline.decline(new DeclineReservationRequest(ReservationWorld.AZMAN, reservationId));

        assertThat(world.customerSchedules.load(Scenes.aisyah().id()).held()).isEmpty();
    }

    @Test
    @Tag("HANDLE-1")
    void onlyTheProviderOfTheRequestCanDeclineIt() {
        String reservationId = world.theCustomerPays();

        assertThatThrownBy(() -> world.decline.decline(new DeclineReservationRequest(ReservationWorld.AISYAH, reservationId)))
                .isInstanceOf(ReservationNotFound.class);
        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.REQUESTED);
        assertThat(ended()).isEmpty();
    }

    @Test
    @Tag("HANDLE-1")
    void aReservationThatWasAcceptedCannotBeDeclined() {
        String reservationId = world.theCustomerPays();
        world.accept.accept(new AcceptReservationRequest(ReservationWorld.AZMAN, reservationId));

        assertThatThrownBy(() -> world.decline.decline(new DeclineReservationRequest(ReservationWorld.AZMAN, reservationId)))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("Only a Requested reservation can be declined. This one is Reserved");
        assertThat(ended()).isEmpty();
        assertThat(world.providerSchedules.load(ReservationWorld.KEMAS_HOME).held()).hasSize(1);
    }
}
