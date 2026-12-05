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
import com.homa.reservation.usecase.dto.WithdrawReservationRequest;
import com.homa.reservation.usecase.dto.WithdrawReservationResponse;
import com.homa.reservation.usecase.exception.ReservationNotFound;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class CustomerWithdrawReservationTest {

    private final ReservationWorld world = new ReservationWorld();

    private List<ReservationEndedIE> ended() {
        return world.publisher.published(ReservationEndedIE.class);
    }

    @Test
    @Tag("CHANGE-2")
    void theCustomerWithdrawsHerRequestForFreeAndIsRefundedInFull() {
        String reservationId = world.theCustomerPays();

        WithdrawReservationResponse response =
                world.withdraw.withdraw(new WithdrawReservationRequest(ReservationWorld.AISYAH, reservationId));

        assertThat(response.status()).isEqualTo("Withdrawn");
        assertThat(response.customerRefundSen()).isEqualTo(Money.ofRinggit(220).sen());
        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.WITHDRAWN);
    }

    @Test
    @Tag("CHANGE-2")
    void paymentIsToldToRefundTheCustomerInFullWhenSheWithdraws() {
        String reservationId = world.theCustomerPays();

        world.withdraw.withdraw(new WithdrawReservationRequest(ReservationWorld.AISYAH, reservationId));

        assertThat(ended()).hasSize(1);
        assertThat(ended().get(0).status()).isEqualTo("WITHDRAWN");
        assertThat(ended().get(0).reservationId()).isEqualTo(reservationId);
        assertThat(ended().get(0).customerRefund()).isEqualTo(Money.ofRinggit(220));
        assertThat(ended().get(0).providerEarning()).isEqualTo(Money.ofSen(0));
    }

    @Test
    @Tag("CHANGE-2")
    void withdrawingFreesTheTimeOfBothTheCustomerAndTheProvider() {
        String reservationId = world.theCustomerPays();

        world.withdraw.withdraw(new WithdrawReservationRequest(ReservationWorld.AISYAH, reservationId));

        assertThat(world.providerSchedules.load(ReservationWorld.KEMAS_HOME).held()).isEmpty();
        assertThat(world.customerSchedules.load(Scenes.aisyah().id()).held()).isEmpty();
    }

    @Test
    @Tag("CHANGE-2")
    void customerCannotActOnSomeoneElsesReservation() {
        String reservationId = world.theCustomerPays();

        assertThatThrownBy(() -> world.withdraw.withdraw(new WithdrawReservationRequest(ReservationWorld.MEI, reservationId)))
                .isInstanceOf(ReservationNotFound.class);
        assertThatThrownBy(() -> world.withdraw.withdraw(new WithdrawReservationRequest(ReservationWorld.AZMAN, reservationId)))
                .isInstanceOf(ReservationNotFound.class);
        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.REQUESTED);
    }

    @Test
    @Tag("CHANGE-3")
    void whenTheProviderAcceptsFirstTheCustomersWithdrawalFindsTheReservationReserved() {
        String reservationId = world.theCustomerPays();
        world.accept.accept(new AcceptReservationRequest(ReservationWorld.AZMAN, reservationId));

        assertThatThrownBy(() -> world.withdraw.withdraw(new WithdrawReservationRequest(ReservationWorld.AISYAH, reservationId)))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("Only a Requested reservation can be withdrawn. This one is Reserved");
        assertThat(ended()).isEmpty();
        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.RESERVED);
    }

    @Test
    @Tag("CHANGE-3")
    void whenTheCustomerWithdrawsFirstTheProvidersAcceptanceFindsTheReservationWithdrawn() {
        String reservationId = world.theCustomerPays();
        world.withdraw.withdraw(new WithdrawReservationRequest(ReservationWorld.AISYAH, reservationId));

        assertThatThrownBy(() -> world.accept.accept(new AcceptReservationRequest(ReservationWorld.AZMAN, reservationId)))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("Only a Requested reservation can be accepted. This one is Withdrawn");
        assertThatThrownBy(() -> world.decline.decline(new DeclineReservationRequest(ReservationWorld.AZMAN, reservationId)))
                .isInstanceOf(ReservationRuleViolation.class);
        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.WITHDRAWN);
        assertThat(ended()).hasSize(1);
    }
}
