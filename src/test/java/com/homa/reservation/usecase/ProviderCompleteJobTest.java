package com.homa.reservation.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.ReservationCompletedIE;
import com.homa.ie.events.ReservationEndedIE;
import com.homa.kernel.Money;
import com.homa.reservation.domain.ReservationStatus;
import com.homa.reservation.domain.Scenes;
import com.homa.reservation.domain.exception.ReservationRuleViolation;
import com.homa.reservation.usecase.dto.CompleteJobRequest;
import com.homa.reservation.usecase.dto.CompleteJobResponse;
import com.homa.reservation.usecase.dto.RequestAfterPhotoUploadRequest;
import com.homa.reservation.usecase.exception.PhotoNotUploaded;
import com.homa.reservation.usecase.exception.ReservationNotFound;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ProviderCompleteJobTest {

    private static final List<String> KITCHEN = List.of("photos/kitchen-after");

    private final ReservationWorld world = new ReservationWorld();

    private CompleteJobRequest azmanCompletes(String reservationId, List<String> photos) {
        return new CompleteJobRequest(ReservationWorld.AZMAN, reservationId, photos);
    }

    @Test
    @Tag("HANDLE-3")
    void atTwoPmTheProviderMarksTheJobCompletedWithAPhotoOfTheKitchen() {
        String reservationId = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(14, 0);

        String photo = world.theProviderUploadsAPhoto(reservationId);

        CompleteJobResponse response = world.completeJob.complete(azmanCompletes(reservationId, List.of(photo)));

        assertThat(response.status()).isEqualTo("Completed");
        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.COMPLETED);
        assertThat(world.reservation(reservationId).afterPhotos()).containsExactly(photo);
    }

    @Test
    @Tag("HANDLE-3")
    void thePhotoIsKeptForSupportToCheckLater() {
        String reservationId = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(14, 0);

        String kitchen = world.theProviderUploadsAPhoto(reservationId);
        String bathroom = world.theProviderUploadsAPhoto(reservationId);
        world.completeJob.complete(azmanCompletes(reservationId, List.of(kitchen, bathroom)));

        assertThat(world.view
                        .view(new com.homa.reservation.usecase.dto.ViewReservationRequest(
                                ReservationWorld.AISYAH, reservationId))
                        .afterPhotos())
                .containsExactly("https://files.example/view/" + kitchen, "https://files.example/view/" + bathroom);
    }

    @Test
    @Tag("HANDLE-3")
    void theJobCannotBeMarkedCompletedBeforeItEnds() {
        String reservationId = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(13, 59);

        assertThatThrownBy(() -> world.completeJob.complete(azmanCompletes(reservationId, KITCHEN)))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("The job has not ended yet");
        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(world.publisher.published(ReservationCompletedIE.class)).isEmpty();
        assertThat(world.notifier.completed()).isEmpty();
    }

    @Test
    @Tag("HANDLE-3")
    void theJobCannotBeMarkedCompletedWithoutAPhoto() {
        String reservationId = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(14, 0);

        assertThatThrownBy(() -> world.completeJob.complete(azmanCompletes(reservationId, List.of())))
                .isInstanceOf(ReservationRuleViolation.class);
        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(world.publisher.published(ReservationCompletedIE.class)).isEmpty();
    }

    @Test
    @Tag("HANDLE-3")
    void aRequestTheProviderHasNotAcceptedCannotBeCompleted() {
        String reservationId = world.theCustomerPays();
        world.clock.advance(Duration.between(world.clock.instant(), Scenes.saturdayAt(14, 0)));

        assertThatThrownBy(() -> world.completeJob.complete(azmanCompletes(reservationId, KITCHEN)))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("Only a Reserved reservation can be completed. This one is Requested");
    }

    @Test
    @Tag("HANDLE-3")
    void onlyTheProviderOfTheJobCanMarkItCompleted() {
        String reservationId = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(14, 0);

        assertThatThrownBy(() -> world.completeJob.complete(
                        new CompleteJobRequest(ReservationWorld.AISYAH, reservationId, KITCHEN)))
                .isInstanceOf(ReservationNotFound.class);
        assertThatThrownBy(() -> world.completeJob.complete(
                        new CompleteJobRequest("GOOGLE:google-rina", reservationId, KITCHEN)))
                .isInstanceOf(ReservationNotFound.class);
        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.RESERVED);
    }

    @Test
    @Tag("HANDLE-3")
    void aReservationThatDoesNotExistCannotBeCompleted() {
        assertThatThrownBy(() -> world.completeJob.complete(azmanCompletes("no-such-reservation", KITCHEN)))
                .isInstanceOf(ReservationNotFound.class);
    }

    @Test
    @Tag("JOB-3")
    void completingTheJobNotifiesTheCustomerWithThePhoto() {
        String reservationId = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(14, 1);

        String kitchen = world.theProviderUploadsAPhoto(reservationId);
        String bathroom = world.theProviderUploadsAPhoto(reservationId);
        world.completeJob.complete(azmanCompletes(reservationId, List.of(kitchen, bathroom)));

        assertThat(world.notifier.completed())
                .containsExactly(new RecordingReservationNotifier.Told(
                        ReservationWorld.AISYAH, reservationId, "https://files.example/view/" + kitchen));
        assertThat(world.publisher.published(com.homa.ie.events.ReservationCompletedIE.class)).hasSize(1);
    }

    @Test
    @Tag("JOB-3")
    void noOneIsToldWhenTheJobCannotBeCompleted() {
        String reservationId = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(10, 0);

        assertThatThrownBy(() -> world.completeJob.complete(azmanCompletes(reservationId, KITCHEN)))
                .isInstanceOf(ReservationRuleViolation.class);

        assertThat(world.notifier.completed()).isEmpty();
    }

    @Test
    @Tag("JOB-2")
    @Tag("PAID-2")
    void paymentIsToldThatTheProviderEarnedTheWholeTotalAndWhenTheProtectionWindowEnds() {
        String reservationId = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(14, 0);

        CompleteJobResponse response = world.completeJob.complete(
                azmanCompletes(reservationId, List.of(world.theProviderUploadsAPhoto(reservationId))));

        assertThat(world.publisher.published(ReservationCompletedIE.class)).hasSize(1);
        ReservationCompletedIE event = world.publisher.published(ReservationCompletedIE.class).get(0);
        assertThat(event.reservationId()).isEqualTo(reservationId);
        assertThat(event.customerId()).isEqualTo(Scenes.aisyah().id().value());
        assertThat(event.customerAccount()).isEqualTo(ReservationWorld.AISYAH);
        assertThat(event.providerId()).isEqualTo(ReservationWorld.KEMAS_HOME.value());
        assertThat(event.providerAccount()).isEqualTo(ReservationWorld.AZMAN);
        assertThat(event.providerEarning()).isEqualTo(Money.ofRinggit(220));
        assertThat(event.protectionWindowEnd()).isEqualTo(Scenes.saturdayAt(14, 0).plus(Duration.ofHours(24)));
        assertThat(event.occurredAt()).isEqualTo(world.clock.instant());
        assertThat(event.eventId()).isNotBlank();
        assertThat(response.protectionWindowEnd()).isEqualTo(event.protectionWindowEnd());
    }

    @Test
    @Tag("JOB-2")
    void theJobIsPaidAsTheHoursBookedWhenTheProviderMarksItOnMonday() {
        String reservationId = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(14, 0);
        world.clock.advance(Duration.ofDays(2));

        world.theProviderCompletesTheJob(reservationId);

        assertThat(world.publisher.published(ReservationCompletedIE.class).get(0).providerEarning())
                .isEqualTo(Money.ofRinggit(220));
    }

    @Test
    @Tag("HANDLE-3")
    void aCompletedJobDoesNotHoldTheProvidersTimeAnyMore() {
        String reservationId = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(14, 0);
        assertThat(world.providerSchedules.load(ReservationWorld.KEMAS_HOME).held()).hasSize(1);

        world.theProviderCompletesTheJob(reservationId);

        assertThat(world.providerSchedules.load(ReservationWorld.KEMAS_HOME).held()).isEmpty();
        assertThat(world.customerSchedules.load(Scenes.aisyah().id()).held()).isEmpty();
    }

    @Test
    @Tag("HANDLE-3")
    void completingTellsPaymentItCompletedAndDoesNotSayTheReservationEnded() {
        String reservationId = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(14, 0);

        world.theProviderCompletesTheJob(reservationId);

        assertThat(world.publisher.published(ReservationEndedIE.class)).isEmpty();
        assertThat(world.publisher.published(ReservationCompletedIE.class)).hasSize(1);
    }

    @Test
    @Tag("HANDLE-3")
    void aPhotoThatWasNeverUploadedCannotBeUsedToCompleteTheJob() {
        String reservationId = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(14, 0);
        String slotKey = world.photoUpload
                .requestUpload(new RequestAfterPhotoUploadRequest(
                        ReservationWorld.AZMAN, reservationId, "image/jpeg", 200_000))
                .key();

        assertThatThrownBy(() -> world.completeJob.complete(azmanCompletes(reservationId, List.of(slotKey))))
                .isInstanceOf(PhotoNotUploaded.class)
                .hasMessage("Upload the after-photo for this reservation before marking the job Completed");
        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(world.publisher.published(ReservationCompletedIE.class)).isEmpty();
        assertThat(world.notifier.completed()).isEmpty();
    }

    @Test
    @Tag("HANDLE-3")
    void aPhotoUploadedForAnotherReservationCannotBeUsedToCompleteTheJob() {
        String reservationId = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(14, 0);
        world.media.uploaded("reservation/another-reservation/photo-9");

        assertThatThrownBy(() -> world.completeJob.complete(
                        azmanCompletes(reservationId, List.of("reservation/another-reservation/photo-9"))))
                .isInstanceOf(PhotoNotUploaded.class);
        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.RESERVED);
    }

    @Test
    @Tag("HANDLE-3")
    void oneMissingPhotoAmongTheOnesQuotedStopsTheJobFromBeingCompleted() {
        String reservationId = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(14, 0);
        String kitchen = world.theProviderUploadsAPhoto(reservationId);

        assertThatThrownBy(() -> world.completeJob.complete(
                        azmanCompletes(reservationId, List.of(kitchen, "reservation/" + reservationId + "/never-sent"))))
                .isInstanceOf(PhotoNotUploaded.class);
        assertThat(world.reservation(reservationId).status()).isEqualTo(ReservationStatus.RESERVED);
    }
}
