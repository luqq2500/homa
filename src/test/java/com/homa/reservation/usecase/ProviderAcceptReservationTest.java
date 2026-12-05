package com.homa.reservation.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.reservation.domain.ReservationStatus;
import com.homa.reservation.domain.exception.ReservationRuleViolation;
import com.homa.reservation.usecase.dto.AcceptReservationRequest;
import com.homa.reservation.usecase.dto.AcceptReservationResponse;
import com.homa.reservation.usecase.exception.ReservationNotFound;
import java.time.Duration;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ProviderAcceptReservationTest {

    private final ReservationWorld world = new ReservationWorld();

    @Test
    @Tag("RES-15")
    void theProviderAcceptsTheCustomersRequestAndItIsReserved() {
        String reservationId = world.theCustomerPays();
        world.clock.advance(Duration.ofHours(2));

        AcceptReservationResponse response =
                world.accept.accept(new AcceptReservationRequest(ReservationWorld.AZMAN, reservationId));

        assertThat(response.status()).isEqualTo("Reserved");
        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.RESERVED);
    }

    @Test
    @Tag("RES-15")
    void acceptingKeepsTheTimeHeldForTheCustomer() {
        String reservationId = world.theCustomerPays();

        world.accept.accept(new AcceptReservationRequest(ReservationWorld.AZMAN, reservationId));

        assertThat(world.providerSchedules.load(ReservationWorld.KEMAS_HOME).held()).hasSize(1);
        assertThat(world.customerSchedules.load(world.reservation(reservationId).checkout().customerId()).held())
                .hasSize(1);
    }

    @Test
    @Tag("RES-15")
    void theCustomerCannotAcceptHerOwnRequest() {
        String reservationId = world.theCustomerPays();

        assertThatThrownBy(() -> world.accept.accept(new AcceptReservationRequest(ReservationWorld.AISYAH, reservationId)))
                .isInstanceOf(ReservationNotFound.class);
        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.REQUESTED);
    }

    @Test
    @Tag("RES-15")
    @Tag("SETUP-3")
    void providerCannotActOnAnotherProvidersReservation() {
        String reservationId = world.theCustomerPays();

        assertThatThrownBy(() -> world.accept.accept(new AcceptReservationRequest("GOOGLE:google-rina", reservationId)))
                .isInstanceOf(ReservationNotFound.class)
                .hasMessage("There is no reservation " + reservationId + " for you");
    }

    @Test
    @Tag("RES-15")
    void aRequestThatDoesNotExistCannotBeAccepted() {
        assertThatThrownBy(() -> world.accept.accept(new AcceptReservationRequest(ReservationWorld.AZMAN, "nothing")))
                .isInstanceOf(ReservationNotFound.class);
    }

    @Test
    @Tag("RES-16")
    @Tag("RES-15")
    void acceptanceAfterTheDeadlineFailsBeforeTheExpiryJobRuns() {
        String reservationId = world.theCustomerPays();
        world.clock.advance(Duration.ofHours(24).plusMinutes(5));

        assertThatThrownBy(() -> world.accept.accept(new AcceptReservationRequest(ReservationWorld.AZMAN, reservationId)))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("The deadline to answer this reservation has been reached");
        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.REQUESTED);
        assertThat(world.expire.expire()).isEqualTo(1);
        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.EXPIRED);
    }

    @Test
    @Tag("RES-15")
    void aReservationThatWasAlreadyAcceptedCannotBeAcceptedAgain() {
        String reservationId = world.theCustomerPays();
        world.accept.accept(new AcceptReservationRequest(ReservationWorld.AZMAN, reservationId));

        assertThatThrownBy(() -> world.accept.accept(new AcceptReservationRequest(ReservationWorld.AZMAN, reservationId)))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("Only a Requested reservation can be accepted. This one is Reserved");
    }
}
