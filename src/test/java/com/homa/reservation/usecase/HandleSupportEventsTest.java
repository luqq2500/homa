package com.homa.reservation.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.NoShowConfirmedIE;
import com.homa.ie.events.ProviderSuspendedIE;
import com.homa.ie.events.ReservationEndedIE;
import com.homa.kernel.Money;
import com.homa.reservation.domain.CustomerId;
import com.homa.reservation.domain.CustomerProfile;
import com.homa.reservation.domain.EndCause;
import com.homa.reservation.domain.HomeAddress;
import com.homa.reservation.domain.ReservationStatus;
import com.homa.reservation.domain.Scenes;
import com.homa.reservation.domain.exception.ReservationRuleViolation;
import com.homa.reservation.usecase.dto.CompleteJobRequest;
import com.homa.reservation.usecase.dto.ReadCompletionPhotosRequest;
import com.homa.reservation.usecase.dto.ReadCompletionPhotosResponse;
import com.homa.reservation.usecase.exception.ReservationNotFound;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** What Support decides, as Reservation carries it out: a confirmed no-show, and a provider's suspension. */
class HandleSupportEventsTest {

    private final ReservationWorld world = new ReservationWorld();

    private void supportConfirms(String reservationId, String noShow) {
        world.noShowConfirmed.handle(
                new NoShowConfirmedIE(UUID.randomUUID().toString(), world.clock.instant(), reservationId, noShow));
    }

    private void supportSuspendsKemasHome() {
        world.providerSuspended.handle(new ProviderSuspendedIE(
                UUID.randomUUID().toString(), world.clock.instant(), ReservationWorld.KEMAS_HOME.value(), "Two no-shows"));
    }

    private List<ReservationEndedIE> ended() {
        return world.publisher.published(ReservationEndedIE.class);
    }

    @Test
    @Tag("REPORT-6")
    void aConfirmedProviderNoShowRefundsTheCustomerInFullAndTellsPayment() {
        String reservationId = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(10, 10);

        supportConfirms(reservationId, "PROVIDER");

        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(world.reservation(reservationId).endCause()).contains(EndCause.PROVIDER_NO_SHOW);
        assertThat(ended()).singleElement().satisfies(event -> {
            assertThat(event.cause()).isEqualTo("PROVIDER_NO_SHOW");
            assertThat(event.customerRefund()).isEqualTo(Money.ofRinggit(220));
            assertThat(event.providerEarning()).isEqualTo(Money.ofSen(0));
            assertThat(event.endedBeforeStart()).isFalse();
        });
    }

    @Test
    @Tag("REPORT-7")
    void aJobMarkedCompletedBecomesCancelledWhenAProviderNoShowIsConfirmed() {
        String reservationId = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(14, 0);
        world.completeJob.complete(new CompleteJobRequest(ReservationWorld.AZMAN, reservationId, List.of("photos/kitchen-after")));
        world.clockMovesTo(Scenes.saturdayAt(14, 0).plusSeconds(20 * 3600));

        supportConfirms(reservationId, "PROVIDER");

        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(ended()).singleElement().satisfies(event -> {
            assertThat(event.customerRefund()).isEqualTo(Money.ofRinggit(220));
            assertThat(event.providerEarning()).isEqualTo(Money.ofSen(0));
        });
    }

    @Test
    @Tag("REPORT-8")
    void aConfirmedCustomerNoShowPaysTheProviderSeventyAndRefundsOneHundredFifty() {
        String reservationId = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(10, 10);

        supportConfirms(reservationId, "CUSTOMER");

        assertThat(world.reservation(reservationId).endCause()).contains(EndCause.CUSTOMER_NO_SHOW);
        assertThat(ended()).singleElement().satisfies(event -> {
            assertThat(event.cause()).isEqualTo("CUSTOMER_NO_SHOW");
            assertThat(event.customerRefund()).isEqualTo(Money.ofRinggit(150));
            assertThat(event.providerEarning()).isEqualTo(Money.ofRinggit(70));
        });
    }

    @Test
    @Tag("REPORT-8")
    void aCustomerNoShowCannotBeConfirmedOnACompletedReservation() {
        String reservationId = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(14, 0);
        world.completeJob.complete(new CompleteJobRequest(ReservationWorld.AZMAN, reservationId, List.of("photos/kitchen-after")));

        assertThatThrownBy(() -> supportConfirms(reservationId, "CUSTOMER")).isInstanceOf(ReservationRuleViolation.class);
        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.COMPLETED);
        assertThat(ended()).isEmpty();
    }

    @Test
    @Tag("REPORT-6")
    void aNoShowOfAnUnknownReservationOrAnUnknownPartyIsNotHandled() {
        String reservationId = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(10, 10);

        assertThatThrownBy(() -> supportConfirms("reservation-9", "PROVIDER")).isInstanceOf(ReservationNotFound.class);
        assertThatIllegalArgumentException().isThrownBy(() -> supportConfirms(reservationId, "HELPER"));
        assertThat(ended()).isEmpty();
    }

    @Test
    @Tag("REPORT-11")
    void suspensionEndsEveryAffectedReservation() {
        CustomerProfile third = new CustomerProfile(
                new CustomerId("third-1"), "GOOGLE:google-third", new HomeAddress("3 Jalan Melur", "Salak Tinggi", "Red gate"), Scenes.MONDAY_20_00);
        world.customerProfiles.save(third);
        String completed = world.startsACheckout(third, ReservationWorld.KEMAS_HOME, 8, 1, 2).checkoutId();
        world.paymentIsConfirmed(completed);
        world.accept.accept(new com.homa.reservation.usecase.dto.AcceptReservationRequest(ReservationWorld.AZMAN, completed));
        String reserved = world.theCustomerPays();
        world.accept.accept(new com.homa.reservation.usecase.dto.AcceptReservationRequest(ReservationWorld.AZMAN, reserved));
        String requested = world.startsACheckout(Scenes.mei(), ReservationWorld.KEMAS_HOME, 15, 2, 2).checkoutId();
        world.paymentIsConfirmed(requested);
        world.clockMovesTo(Scenes.saturdayAt(9, 0));
        world.completeJob.complete(new CompleteJobRequest(ReservationWorld.AZMAN, completed, List.of("photos/after")));
        world.clockMovesTo(Scenes.saturdayAt(11, 0));

        supportSuspendsKemasHome();

        assertThat(world.reservation(completed).status()).isEqualTo(ReservationStatus.COMPLETED);
        assertThat(world.reservation(reserved).status()).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(world.reservation(reserved).endCause()).contains(EndCause.SUSPENDED);
        assertThat(world.reservation(requested).status()).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(ended()).hasSize(2).allSatisfy(event -> assertThat(event.cause()).isEqualTo("SUSPENDED"));
        assertThat(ended()).extracting(ReservationEndedIE::reservationId).containsExactlyInAnyOrder(reserved, requested);
        assertThat(ended().stream().filter(event -> event.reservationId().equals(reserved)).findFirst().orElseThrow()
                        .customerRefund())
                .isEqualTo(Money.ofRinggit(220));
    }

    @Test
    @Tag("REPORT-11")
    void suspendingAProviderWithNothingOpenOrAnotherProviderEndsNothing() {
        String reservationId = world.aisyahsJobIsReserved();

        world.providerSuspended.handle(new ProviderSuspendedIE(
                UUID.randomUUID().toString(), world.clock.instant(), "another-provider", "Two no-shows"));

        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(ended()).isEmpty();
    }

    @Test
    @Tag("HANDLE-5")
    void supportReadsTheAfterPhotosOfACompletedJob() {
        String reservationId = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(14, 0);
        world.completeJob.complete(new CompleteJobRequest(ReservationWorld.AZMAN, reservationId, List.of("photos/kitchen-after")));

        ReadCompletionPhotosResponse read =
                world.completionPhotos.read(new ReadCompletionPhotosRequest(reservationId));

        assertThat(read.reservationId()).isEqualTo(reservationId);
        assertThat(read.status()).isEqualTo("Completed");
        assertThat(read.afterPhotos()).containsExactly("photos/kitchen-after");
        assertThatThrownBy(() -> world.completionPhotos.read(new ReadCompletionPhotosRequest("reservation-9")))
                .isInstanceOf(ReservationNotFound.class);
    }
}
