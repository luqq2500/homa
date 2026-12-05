package com.homa.reservation.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.Money;
import com.homa.reservation.domain.ProviderTermsBuilder;
import com.homa.reservation.domain.Scenes;
import com.homa.reservation.usecase.dto.AcceptReservationRequest;
import com.homa.reservation.usecase.dto.ViewReservationRequest;
import com.homa.reservation.usecase.dto.ViewReservationResponse;
import com.homa.reservation.usecase.exception.ReservationNotFound;
import java.time.Duration;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ViewReservationTest {

    private final ReservationWorld world = new ReservationWorld();

    @Test
    @Tag("RES-8")
    void theCustomerSeesHerRequestedReservationWithWhatSheBooked() {
        String reservationId = world.theCustomerPays();

        ViewReservationResponse seen = world.view.view(new ViewReservationRequest(ReservationWorld.AISYAH, reservationId));

        assertThat(seen.reservationId()).isEqualTo(reservationId);
        assertThat(seen.status()).isEqualTo("Requested");
        assertThat(seen.customerId()).isEqualTo(Scenes.aisyah().id().value());
        assertThat(seen.providerId()).isEqualTo("kemas-home");
        assertThat(seen.jobs()).containsExactlyInAnyOrder("kitchen cleaning", "laundry folding");
        assertThat(seen.jobStart()).isEqualTo(Scenes.saturdayAt(10, 0));
        assertThat(seen.jobEnd()).isEqualTo(Scenes.saturdayAt(14, 0));
        assertThat(seen.helpers()).isEqualTo(2);
        assertThat(seen.totalSen()).isEqualTo(Money.ofRinggit(220).sen());
        assertThat(seen.requestedAt()).isEqualTo(Scenes.MONDAY_20_00);
        assertThat(seen.acceptanceDeadline()).isEqualTo(Scenes.MONDAY_20_00.plus(Duration.ofHours(24)));
    }

    @Test
    @Tag("RES-9")
    void theReservationShowsTheAddressTheCustomerHadAtCheckout() {
        String reservationId = world.theCustomerPays();

        ViewReservationResponse seen = world.view.view(new ViewReservationRequest(ReservationWorld.AZMAN, reservationId));

        assertThat(seen.address()).isEqualTo("12 Jalan Salak 3");
        assertThat(seen.city()).isEqualTo("Salak Tinggi");
        assertThat(seen.arrivalNote()).isEqualTo("Guardhouse: say unit B-12-3");
    }

    @Test
    @Tag("RES-15")
    void theProviderSeesTheReservationReservedAfterHeAcceptsIt() {
        String reservationId = world.theCustomerPays();
        world.accept.accept(new AcceptReservationRequest(ReservationWorld.AZMAN, reservationId));

        assertThat(world.view.view(new ViewReservationRequest(ReservationWorld.AZMAN, reservationId)).status())
                .isEqualTo("Reserved");
        assertThat(world.view.view(new ViewReservationRequest(ReservationWorld.AISYAH, reservationId)).status())
                .isEqualTo("Reserved");
    }

    @Test
    @Tag("RES-14")
    void aReservationAtAnInstantProviderHasNoDeadline() {
        world.theProviderAnnounces(ProviderTermsBuilder.kemasHome().instant());
        String reservationId = world.theCustomerPays();

        ViewReservationResponse seen = world.view.view(new ViewReservationRequest(ReservationWorld.AISYAH, reservationId));

        assertThat(seen.status()).isEqualTo("Reserved");
        assertThat(seen.acceptanceDeadline()).isNull();
    }

    @Test
    @Tag("RES-8")
    void aPersonWhoIsNeitherTheCustomerNorTheProviderSeesNothing() {
        String reservationId = world.theCustomerPays();

        assertThatThrownBy(() -> world.view.view(new ViewReservationRequest(ReservationWorld.MEI, reservationId)))
                .isInstanceOf(ReservationNotFound.class);
        assertThatThrownBy(() -> world.view.view(new ViewReservationRequest("GOOGLE:stranger", reservationId)))
                .isInstanceOf(ReservationNotFound.class);
    }
}
