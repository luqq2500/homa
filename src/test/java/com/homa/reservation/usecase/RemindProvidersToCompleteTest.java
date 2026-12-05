package com.homa.reservation.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.reservation.domain.ProviderTerms;
import com.homa.reservation.domain.Scenes;
import com.homa.reservation.usecase.dto.AcceptReservationRequest;
import com.homa.reservation.usecase.dto.CompleteJobRequest;
import com.homa.reservation.usecase.dto.ProviderCancelReservationRequest;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class RemindProvidersToCompleteTest {

    private final ReservationWorld world = new ReservationWorld();

    private void clockMovesTo(int hour, int minute) {
        world.clock.advance(Duration.between(world.clock.instant(), Scenes.saturdayAt(hour, minute)));
    }

    @Test
    @Tag("HANDLE-4")
    void dueRemindersAreSentToTheProvider() {
        String reservationId = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(13, 59);

        assertThat(world.remindToComplete.remind()).isZero();
        clockMovesTo(14, 0);
        assertThat(world.remindToComplete.remind()).isEqualTo(1);
        clockMovesTo(15, 59);
        assertThat(world.remindToComplete.remind()).isZero();
        clockMovesTo(16, 0);
        assertThat(world.remindToComplete.remind()).isEqualTo(1);

        assertThat(world.notifier.reminded())
                .containsExactly(
                        new RecordingReservationNotifier.Told(ReservationWorld.AZMAN, reservationId, "reminder"),
                        new RecordingReservationNotifier.Told(ReservationWorld.AZMAN, reservationId, "reminder"));
        assertThat(world.reservation(reservationId).remindersSent()).isEqualTo(2);
        clockMovesTo(18, 0);
        assertThat(world.remindToComplete.remind()).isZero();
        assertThat(world.notifier.reminded()).hasSize(2);
    }

    @Test
    @Tag("HANDLE-4")
    void theProviderIsNotRemindedMoreThanTwiceHoweverLongTheJobStaysUnmarked() {
        world.aisyahsJobIsReservedAndTheClockMovesToSaturday(16, 0);
        world.remindToComplete.remind();
        world.remindToComplete.remind();
        world.clock.advance(Duration.ofDays(3));

        assertThat(world.remindToComplete.remind()).isZero();
        assertThat(world.notifier.reminded()).hasSize(1);
    }

    @Test
    @Tag("HANDLE-4")
    void noReminderOnceCompletedOrEnded() {
        String reservationId = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(14, 0);
        world.remindToComplete.remind();
        world.completeJob.complete(
                new CompleteJobRequest(ReservationWorld.AZMAN, reservationId, List.of("photos/kitchen-after")));
        clockMovesTo(16, 0);

        assertThat(world.remindToComplete.remind()).isZero();
        assertThat(world.notifier.reminded()).hasSize(1);

        ReservationWorld cancelled = new ReservationWorld();
        String cancelledId = cancelled.aisyahsJobIsReservedAndTheClockMovesToSaturday(12, 0);
        cancelled.providerCancel.cancel(new ProviderCancelReservationRequest(ReservationWorld.AZMAN, cancelledId));
        cancelled.clockMovesTo(Scenes.saturdayAt(16, 0));
        assertThat(cancelled.remindToComplete.remind()).isZero();
        assertThat(cancelled.notifier.reminded()).isEmpty();
    }

    @Test
    @Tag("HANDLE-4")
    void aRequestTheProviderNeverAnsweredIsNotRemindedAbout() {
        world.theCustomerPays();
        clockMovesTo(16, 0);

        assertThat(world.remindToComplete.remind()).isZero();
        assertThat(world.notifier.reminded()).isEmpty();
    }

    @Test
    @Tag("HANDLE-4")
    void everyJobThatEndedWithoutBeingMarkedCompletedIsRemindedAbout() {
        String aisyahsJob = world.theCustomerPays();
        world.accept.accept(new AcceptReservationRequest(ReservationWorld.AZMAN, aisyahsJob));
        String meisJob = world.startsACheckout(Scenes.mei(), ReservationWorld.KEMAS_HOME, 15, 1, 1).checkoutId();
        world.paymentIsConfirmed(meisJob);
        world.accept.accept(new AcceptReservationRequest(ReservationWorld.AZMAN, meisJob));

        clockMovesTo(14, 0);
        assertThat(world.remindToComplete.remind()).isEqualTo(1);
        clockMovesTo(16, 0);
        assertThat(world.remindToComplete.remind()).isEqualTo(2);
    }

    @Test
    @Tag("HANDLE-4")
    void aProviderWhoWasNotRemindedForAWhileIsRemindedOnceNotTwice() {
        String reservationId = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(17, 0);

        assertThat(world.remindToComplete.remind()).isEqualTo(1);
        assertThat(world.remindToComplete.remind()).isZero();
        assertThat(world.notifier.reminded()).hasSize(1);
        assertThat(world.reservation(reservationId).remindersSent()).isEqualTo(2);
    }

    @Test
    @Tag("HANDLE-4")
    void aReminderForAProviderWhoseTermsAreNotKnownWaitsUntilTheyAre() {
        String reservationId = world.aisyahsJobIsReservedAndTheClockMovesToSaturday(14, 0);
        ProviderTerms kemasHome = world.providerTerms.find(ReservationWorld.KEMAS_HOME).orElseThrow();
        world.providerTerms.forget(ReservationWorld.KEMAS_HOME);

        assertThat(world.remindToComplete.remind()).isZero();
        assertThat(world.notifier.reminded()).isEmpty();
        assertThat(world.reservation(reservationId).remindersSent()).isZero();

        world.providerTerms.save(kemasHome);
        assertThat(world.remindToComplete.remind()).isEqualTo(1);
        assertThat(world.reservation(reservationId).remindersSent()).isEqualTo(1);
    }
}
