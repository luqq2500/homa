package com.homa.reservation.domain;

import static com.homa.reservation.domain.Scenes.MONDAY_20_00;
import static com.homa.reservation.domain.Scenes.aisyah;
import static com.homa.reservation.domain.Scenes.saturdayAt;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import com.homa.reservation.domain.exception.ReservationRuleViolation;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Kemas Home's job for Aisyah: Saturday 10:00 to 14:00, two helpers, RM220. It is done at 14:00. */
class ReservationCompletionTest {

    private static final ProviderTerms KEMAS_HOME = ProviderTermsBuilder.kemasHome().build();
    private static final Instant JOB_END = saturdayAt(14, 0);
    private static final List<String> KITCHEN_PHOTO = List.of("photos/kitchen-after");

    private static Reservation reservedForAisyah() {
        Reservation reservation = Reservation.request(Scenes.aisyahsCheckout(), KEMAS_HOME, MONDAY_20_00);
        reservation.accept(MONDAY_20_00.plus(Duration.ofHours(2)));
        return reservation;
    }

    private static Reservation reservedWith(HomaValues homa) {
        Checkout checkout = Checkout.start(
                ReservationId.generate(),
                aisyah(),
                KEMAS_HOME,
                Set.of("kitchen cleaning"),
                Scenes.SATURDAY,
                LocalTime.of(10, 0),
                Duration.ofHours(4),
                2,
                homa,
                MONDAY_20_00);
        Reservation reservation = Reservation.request(checkout, KEMAS_HOME, MONDAY_20_00);
        reservation.accept(MONDAY_20_00.plus(Duration.ofHours(2)));
        return reservation;
    }

    // Marking the job Completed

    @Test
    @Tag("HANDLE-3")
    void atTwoPmAzmanUploadsAPhotoOfTheKitchenAndMarksTheJobCompleted() {
        Reservation reservation = reservedForAisyah();

        reservation.complete(JOB_END, KITCHEN_PHOTO);

        assertThat(reservation.status()).isEqualTo(ReservationStatus.COMPLETED);
        assertThat(reservation.endedAt()).contains(JOB_END);
        assertThat(reservation.afterPhotos()).containsExactly("photos/kitchen-after");
    }

    @Test
    @Tag("HANDLE-3")
    void theJobCanBeMarkedCompletedAnyTimeAfterItsEndSuchAsOnMonday() {
        Reservation reservation = reservedForAisyah();
        Instant mondayMorning = saturdayAt(14, 0).plus(Duration.ofDays(2)).minus(Duration.ofHours(4));

        reservation.complete(mondayMorning, KITCHEN_PHOTO);

        assertThat(reservation.status()).isEqualTo(ReservationStatus.COMPLETED);
        assertThat(reservation.endedAt()).contains(mondayMorning);
    }

    @Test
    @Tag("HANDLE-3")
    void aJobCannotBeMarkedCompletedBeforeItsEnd() {
        Reservation reservation = reservedForAisyah();

        assertThatThrownBy(() -> reservation.complete(JOB_END.minusSeconds(1), KITCHEN_PHOTO))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("The job has not ended yet");
        assertThat(reservation.status()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(reservation.afterPhotos()).isEmpty();
        assertThat(reservation.endedAt()).isEmpty();
    }

    @Test
    @Tag("HANDLE-3")
    void aJobCannotBeMarkedCompletedWithoutAnAfterPhoto() {
        Reservation reservation = reservedForAisyah();

        assertThatThrownBy(() -> reservation.complete(JOB_END, List.of()))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("Add at least one after-photo to complete the job");
        assertThatThrownBy(() -> reservation.complete(JOB_END, null))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("Add at least one after-photo to complete the job");
        assertThat(reservation.status()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(reservation.afterPhotos()).isEmpty();
    }

    @Test
    @Tag("HANDLE-3")
    void everyAfterPhotoNeedsItsKey() {
        Reservation reservation = reservedForAisyah();

        for (List<String> photos : List.of(
                Arrays.asList("photos/kitchen-after", null),
                List.of("photos/kitchen-after", ""),
                List.of("photos/kitchen-after", "  "))) {
            assertThatThrownBy(() -> reservation.complete(JOB_END, photos))
                    .isInstanceOf(ReservationRuleViolation.class)
                    .hasMessage("Every after-photo needs its key");
        }
        assertThat(reservation.status()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(reservation.afterPhotos()).isEmpty();
    }

    @Test
    @Tag("HANDLE-3")
    void severalAfterPhotosAreKeptInTheOrderTheyWereSent() {
        Reservation reservation = reservedForAisyah();

        reservation.complete(JOB_END, List.of("photos/kitchen", "photos/bathroom"));

        assertThat(reservation.afterPhotos()).containsExactly("photos/kitchen", "photos/bathroom");
    }

    @Test
    @Tag("HANDLE-3")
    void aRequestKemasHomeHasNotAcceptedCannotBeCompleted() {
        Reservation reservation = Reservation.request(Scenes.aisyahsCheckout(), KEMAS_HOME, MONDAY_20_00);

        assertThatThrownBy(() -> reservation.complete(JOB_END, KITCHEN_PHOTO))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("Only a Reserved reservation can be completed. This one is Requested");
    }

    @Test
    @Tag("HANDLE-3")
    void aJobThatIsAlreadyCompletedCannotBeCompletedAgain() {
        Reservation reservation = reservedForAisyah();
        reservation.complete(JOB_END, KITCHEN_PHOTO);

        assertThatThrownBy(() -> reservation.complete(JOB_END.plusSeconds(1), List.of("photos/other")))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("Only a Reserved reservation can be completed. This one is Completed");
        assertThat(reservation.afterPhotos()).containsExactly("photos/kitchen-after");
    }

    // What the customer pays

    @Test
    @Tag("JOB-2")
    void theTeamFinishesAtHalfPastOneButAisyahStillPaysForFourHours() {
        Reservation reservation = reservedForAisyah();

        MoneyOutcome outcome = reservation.complete(JOB_END, KITCHEN_PHOTO);

        assertThat(outcome.providerEarning()).isEqualTo(Money.ofRinggit(220));
        assertThat(outcome.customerRefund()).isEqualTo(Money.ofSen(0));
        assertThat(outcome.total()).isEqualTo(reservation.total());
    }

    @Test
    @Tag("JOB-2")
    void theHoursBookedArePaidWheneverTheJobIsMarkedCompleted() {
        Reservation reservation = reservedForAisyah();

        MoneyOutcome outcome = reservation.complete(JOB_END.plus(Duration.ofDays(2)), KITCHEN_PHOTO);

        assertThat(outcome.providerEarning()).isEqualTo(Money.ofRinggit(220));
    }

    @Test
    @Tag("JOB-1")
    void theReservationSaysHowManyHelpersArriveAndWhenTheJobStarts() {
        Reservation reservation = reservedForAisyah();

        assertThat(reservation.checkout().terms().helpers()).isEqualTo(2);
        assertThat(reservation.checkout().job().start()).isEqualTo(saturdayAt(10, 0));
    }

    // The Protection Window

    @Test
    @Tag("REPORT-1")
    @Tag("PAID-2")
    void protectionWindowEndsSundayAtFourteenHundred() {
        Reservation reservation = reservedForAisyah();

        TimeInterval window = reservation.protectionWindow();

        assertThat(window.start()).isEqualTo(saturdayAt(10, 0));
        assertThat(window.end()).isEqualTo(MalaysiaTime.at(LocalDate.of(2026, 12, 13), LocalTime.of(14, 0)));
    }

    @Test
    @Tag("PAID-2")
    void theProtectionWindowKeepsTheLengthTheCheckoutWasStartedWith() {
        HomaValues twoDays = new HomaValues(
                Duration.ofHours(24), Duration.ofHours(1), Duration.ofHours(24), Duration.ofHours(48), List.of(Duration.ZERO));

        Reservation reservation = reservedWith(twoDays);

        assertThat(reservation.protectionWindow().end())
                .isEqualTo(MalaysiaTime.at(LocalDate.of(2026, 12, 14), LocalTime.of(14, 0)));
    }

    // Reminders to complete

    @Test
    @Tag("HANDLE-4")
    void kemasHomeIsRemindedAtTwoPmAndAgainAtFourPm() {
        Reservation reservation = reservedForAisyah();

        assertThat(reservation.completionReminderDue(JOB_END.minusSeconds(1))).isFalse();
        assertThat(reservation.completionReminderDue(JOB_END)).isTrue();
        reservation.completionReminderSent(JOB_END);
        assertThat(reservation.remindersSent()).isEqualTo(1);

        Instant fourPm = saturdayAt(16, 0);
        assertThat(reservation.completionReminderDue(fourPm.minusSeconds(1))).isFalse();
        assertThat(reservation.completionReminderDue(fourPm)).isTrue();
        reservation.completionReminderSent(fourPm);
        assertThat(reservation.remindersSent()).isEqualTo(2);

        assertThat(reservation.completionReminderDue(saturdayAt(18, 0))).isFalse();
        assertThat(reservation.completionReminderDue(saturdayAt(18, 0).plus(Duration.ofDays(2)))).isFalse();
    }

    @Test
    @Tag("HANDLE-4")
    void aProviderWhoWasNotRemindedForAWhileIsRemindedOnceForTheRemindersMissed() {
        Reservation reservation = reservedForAisyah();

        reservation.completionReminderSent(saturdayAt(17, 0));

        assertThat(reservation.remindersSent()).isEqualTo(2);
        assertThat(reservation.completionReminderDue(saturdayAt(17, 0))).isFalse();
    }

    @Test
    @Tag("HANDLE-4")
    void aReminderThatIsNotDueCannotBeSent() {
        Reservation reservation = reservedForAisyah();

        assertThatThrownBy(() -> reservation.completionReminderSent(JOB_END.minusSeconds(1)))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("No reminder to complete this job is due");
        assertThat(reservation.remindersSent()).isZero();
    }

    @Test
    @Tag("HANDLE-4")
    void aJobMarkedCompletedIsNotRemindedAbout() {
        Reservation reservation = reservedForAisyah();
        reservation.complete(JOB_END, KITCHEN_PHOTO);

        assertThat(reservation.completionReminderDue(saturdayAt(16, 0))).isFalse();
    }

    @Test
    @Tag("HANDLE-4")
    void aRequestKemasHomeHasNotAcceptedIsNotRemindedAbout() {
        Reservation reservation = Reservation.request(Scenes.aisyahsCheckout(), KEMAS_HOME, MONDAY_20_00);

        assertThat(reservation.completionReminderDue(saturdayAt(16, 0))).isFalse();
    }

    @Test
    @Tag("HANDLE-4")
    void theRemindersAreTheOnesTheCheckoutWasStartedWith() {
        HomaValues oneReminder = new HomaValues(
                Duration.ofHours(24), Duration.ofHours(1), Duration.ofHours(24), Duration.ofHours(24), List.of(Duration.ofHours(1)));
        Reservation reservation = reservedWith(oneReminder);

        assertThat(reservation.completionReminderDue(JOB_END)).isFalse();
        assertThat(reservation.completionReminderDue(JOB_END.plus(Duration.ofHours(1)))).isTrue();
        reservation.completionReminderSent(JOB_END.plus(Duration.ofHours(1)));
        assertThat(reservation.completionReminderDue(JOB_END.plus(Duration.ofHours(5)))).isFalse();
    }

    @Test
    @Tag("HANDLE-4")
    void aReservationRestoredFromTheStoreKeepsItsRemindersAndPhotos() {
        Reservation reservation = Reservation.restore(
                Scenes.aisyahsCheckout(),
                ReservationStatus.COMPLETED,
                MONDAY_20_00,
                null,
                JOB_END,
                null,
                List.of("photos/kitchen-after"),
                2,
                7);

        assertThat(reservation.status()).isEqualTo(ReservationStatus.COMPLETED);
        assertThat(reservation.afterPhotos()).containsExactly("photos/kitchen-after");
        assertThat(reservation.remindersSent()).isEqualTo(2);
        assertThat(reservation.version()).isEqualTo(7);
        assertThat(reservation.status().ended()).isTrue();
    }
}
