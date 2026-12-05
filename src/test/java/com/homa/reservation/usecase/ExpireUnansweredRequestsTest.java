package com.homa.reservation.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.ie.events.ReservationEndedIE;
import com.homa.kernel.Money;
import com.homa.reservation.domain.ProviderTermsBuilder;
import com.homa.reservation.domain.ReservationStatus;
import com.homa.reservation.domain.Scenes;
import com.homa.reservation.usecase.dto.AcceptReservationRequest;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ExpireUnansweredRequestsTest {

    private final ReservationWorld world = new ReservationWorld();

    private List<ReservationEndedIE> ended() {
        return world.publisher.published(ReservationEndedIE.class);
    }

    @Test
    @Tag("RES-17")
    void unansweredRequestExpiresAtItsDeadlineWithFullRefund() {
        String reservationId = world.theCustomerPays();
        world.clock.advance(Duration.ofHours(24));

        int expired = world.expire.expire();

        assertThat(expired).isEqualTo(1);
        assertThat(world.notifier.answered())
                .containsExactly(new RecordingReservationNotifier.Told(ReservationWorld.AISYAH, reservationId, "Expired"));
        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.EXPIRED);
        assertThat(ended()).hasSize(1);
        assertThat(ended().get(0).status()).isEqualTo("EXPIRED");
        assertThat(ended().get(0).customerRefund()).isEqualTo(Money.ofRinggit(220));
        assertThat(ended().get(0).providerEarning()).isEqualTo(Money.ofSen(0));
    }

    @Test
    @Tag("RES-10")
    void anExpiryFreesTheProvidersTimeAndTheCustomersTime() {
        world.theCustomerPays();
        world.clock.advance(Duration.ofHours(25));

        world.expire.expire();

        assertThat(world.providerSchedules.load(ReservationWorld.KEMAS_HOME).held()).isEmpty();
        assertThat(world.customerSchedules.load(Scenes.aisyah().id()).held()).isEmpty();
    }

    @Test
    @Tag("RES-17")
    void aRequestStillWithinItsDeadlineIsLeftAlone() {
        String reservationId = world.theCustomerPays();
        world.clock.advance(Duration.ofHours(23));

        int expired = world.expire.expire();

        assertThat(expired).isZero();
        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.REQUESTED);
        assertThat(ended()).isEmpty();
    }

    @Test
    @Tag("RES-17")
    void aReservationTheProviderAcceptedNeverExpires() {
        String reservationId = world.theCustomerPays();
        world.accept.accept(new AcceptReservationRequest(ReservationWorld.AZMAN, reservationId));
        world.clock.advance(Duration.ofDays(2));

        int expired = world.expire.expire();

        assertThat(expired).isZero();
        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.RESERVED);
    }

    @Test
    @Tag("RES-17")
    void aReservationAtAnInstantProviderNeverExpires() {
        world.theProviderAnnounces(ProviderTermsBuilder.kemasHome().instant());
        String reservationId = world.theCustomerPays();
        world.clock.advance(Duration.ofDays(2));

        assertThat(world.expire.expire()).isZero();
        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.RESERVED);
    }

    @Test
    @Tag("RES-16")
    void aRequestMadeJustBeforeTheJobMustBeAnsweredAnHourBeforeItStarts() {
        String checkoutId = world.theCustomerStartsHerCheckout().checkoutId();
        world.clock.advance(Duration.ofDays(4).plusHours(11).plusMinutes(30)); // Saturday 07:30
        world.paymentIsConfirmed(checkoutId);

        world.clock.advance(Duration.ofMinutes(89)); // 08:59, an hour and a minute before the job
        assertThat(world.expire.expire()).isZero();
        world.clock.advance(Duration.ofMinutes(2)); // 09:01
        assertThat(world.expire.expire()).isEqualTo(1);
        assertThat(world.reservation(checkoutId).status()).isEqualTo(ReservationStatus.EXPIRED);
    }

    @Test
    @Tag("RES-17")
    void everyUnansweredRequestExpiresInOneRun() {
        String aisyahs = world.theCustomerPays();
        String meis = world.startsACheckout(Scenes.mei(), ReservationWorld.KEMAS_HOME, 15, 2, 1).checkoutId();
        world.paymentIsConfirmed(meis);
        world.clock.advance(Duration.ofHours(25));

        assertThat(world.expire.expire()).isEqualTo(2);
        assertThat(world.reservation(aisyahs).status()).isEqualTo(ReservationStatus.EXPIRED);
        assertThat(world.reservation(meis).status()).isEqualTo(ReservationStatus.EXPIRED);
        assertThat(world.expire.expire()).isZero();
    }
}
