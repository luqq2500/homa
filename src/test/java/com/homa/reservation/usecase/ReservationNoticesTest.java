package com.homa.reservation.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.reservation.domain.Reservation;
import com.homa.reservation.domain.Scenes;
import com.homa.reservation.usecase.dto.AcceptReservationRequest;
import com.homa.reservation.usecase.dto.DeclineReservationRequest;
import java.time.Duration;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ReservationNoticesTest {

    private final ReservationWorld world = new ReservationWorld();

    @Test
    @Tag("RES-15")
    @Tag("HANDLE-1")
    @Tag("RES-17")
    void customerIsToldWhenReservedDeclinedOrExpired() {
        String accepted = world.startsACheckout(Scenes.aisyah(), ReservationWorld.KEMAS_HOME, 8, 2, 1).checkoutId();
        String declined = world.startsACheckout(Scenes.mei(), ReservationWorld.KEMAS_HOME, 11, 2, 1).checkoutId();
        String ignored = world.startsACheckout(Scenes.aisyah(), ReservationWorld.KEMAS_HOME, 14, 2, 1).checkoutId();
        world.paymentIsConfirmed(accepted);
        world.paymentIsConfirmed(declined);
        world.paymentIsConfirmed(ignored);

        world.accept.accept(new AcceptReservationRequest(ReservationWorld.AZMAN, accepted));
        world.decline.decline(new DeclineReservationRequest(ReservationWorld.AZMAN, declined));
        world.clock.advance(Duration.ofHours(24));
        world.expire.expire();

        assertThat(world.notifier.answered())
                .containsExactly(
                        new RecordingReservationNotifier.Told(ReservationWorld.AISYAH, accepted, "Reserved"),
                        new RecordingReservationNotifier.Told(ReservationWorld.MEI, declined, "Declined"),
                        new RecordingReservationNotifier.Told(ReservationWorld.AISYAH, ignored, "Expired"));
    }

    @Test
    @Tag("RES-15")
    void nobodyIsToldWhenTheirAccountIsNotKnown() {
        Reservation reservation = world.reservation(world.theCustomerPays());

        new ReservationNotices(new InMemoryCustomerProfiles(), new InMemoryProviderTerms(), world.notifier)
                .reserved(reservation);
        new ReservationNotices(new InMemoryCustomerProfiles(), new InMemoryProviderTerms(), world.notifier)
                .aNewRequest(reservation);

        assertThat(world.notifier.answered()).isEmpty();
        assertThat(world.notifier.newRequests()).hasSize(1);
    }
}
