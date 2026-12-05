package com.homa.reservation.domain;

import static com.homa.reservation.domain.Scenes.MONDAY_20_00;
import static com.homa.reservation.domain.Scenes.aisyah;
import static com.homa.reservation.domain.Scenes.saturdayAt;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.Money;
import com.homa.reservation.domain.exception.ReservationRuleViolation;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Aisyah's Saturday job at Kemas Home, 10:00 to 14:00 with two helpers: RM220 in all, a Base Cancellation Fee of RM50 and a
 * travel fee of RM20. Friday 10:00 is 24 hours before it starts.
 */
class ReservationCancellationTest {

    private static final ProviderTerms KEMAS_HOME = ProviderTermsBuilder.kemasHome().build();
    private static final Instant FRIDAY_10_00 = saturdayAt(10, 0).minus(Duration.ofHours(24));
    private static final Instant WEDNESDAY_10_00 = FRIDAY_10_00.minus(Duration.ofDays(2));
    private static final Instant FRIDAY_20_00 = FRIDAY_10_00.plus(Duration.ofHours(10));
    private static final Instant FRIDAY_22_00 = FRIDAY_10_00.plus(Duration.ofHours(12));
    private static final Money TOTAL = Money.ofRinggit(220);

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

    private static void assertCustomerGetsBack(MoneyOutcome outcome, Money refund, Money providerKeeps) {
        assertThat(outcome.customerRefund()).isEqualTo(refund);
        assertThat(outcome.providerEarning()).isEqualTo(providerKeeps);
        assertThat(outcome.total()).isEqualTo(TOTAL);
    }

    // Whether it ended before the job started

    @Test
    @Tag("CHAT-5")
    void aReservationCancelledOnWednesdayEndedBeforeTheJobStarted() {
        Reservation reservation = reservedForAisyah();

        reservation.cancelByCustomer(WEDNESDAY_10_00);

        assertThat(reservation.endedBeforeStart()).isTrue();
    }

    @Test
    @Tag("CHAT-5")
    void aReservationStoppedAt1030EndedAfterTheJobStarted() {
        Reservation reservation = reservedForAisyah();

        reservation.cancelByCustomer(saturdayAt(10, 30));

        assertThat(reservation.endedBeforeStart()).isFalse();
    }

    @Test
    @Tag("CHAT-5")
    void aReservationCancelledAtExactlyTheJobStartEndedAfterTheJobStarted() {
        Reservation reservation = reservedForAisyah();

        reservation.cancelByCustomer(saturdayAt(10, 0));

        assertThat(reservation.endedBeforeStart()).isFalse();
    }

    @Test
    @Tag("CHAT-5")
    void aReservationThatIsStillReservedHasNotEnded() {
        assertThat(reservedForAisyah().endedBeforeStart()).isFalse();
    }

    // Cancelling for free

    @Test
    @Tag("CHANGE-4")
    void theCustomerCancelsOnWednesdayAndGetsRm220Back() {
        Reservation reservation = reservedForAisyah();

        MoneyOutcome outcome = reservation.cancelByCustomer(WEDNESDAY_10_00);

        assertCustomerGetsBack(outcome, Money.ofRinggit(220), Money.ofSen(0));
        assertThat(reservation.status()).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(reservation.endCause()).contains(EndCause.CUSTOMER_CANCELLED);
        assertThat(reservation.endedAt()).contains(WEDNESDAY_10_00);
    }

    @Test
    @Tag("CHANGE-4")
    void cancellationIsFreeUntilFridayTenOClock() {
        MoneyOutcome onWednesday = reservedForAisyah().cancelByCustomer(WEDNESDAY_10_00);
        MoneyOutcome atFriday0959 = reservedForAisyah().cancelByCustomer(FRIDAY_10_00.minus(Duration.ofMinutes(1)));

        assertCustomerGetsBack(onWednesday, Money.ofRinggit(220), Money.ofSen(0));
        assertCustomerGetsBack(atFriday0959, Money.ofRinggit(220), Money.ofSen(0));
    }

    @Test
    @Tag("CHANGE-4")
    void aReservationThatWasRequestedAndAcceptedIsCancelledForFreeAtOnceWhenTheProviderTakesInstantReservations() {
        ProviderTerms instant = ProviderTermsBuilder.kemasHome().instant().build();
        Reservation reservation = Reservation.request(
                Scenes.checkout(aisyah(), instant, 10, 4, 2), instant, MONDAY_20_00);

        MoneyOutcome outcome = reservation.cancelByCustomer(MONDAY_20_00.plusSeconds(60));

        assertCustomerGetsBack(outcome, Money.ofRinggit(220), Money.ofSen(0));
    }

    // Cancelling within 24 hours of the job start

    @Test
    @Tag("CHANGE-5")
    void baseCancellationFeeIsFiftyRinggit() {
        assertThat(Scenes.aisyahsCheckout().terms().baseCancellationFee()).isEqualTo(Money.ofRinggit(50));
    }

    @Test
    @Tag("CHANGE-5")
    void cancellationAtFridayTenOClockPaysFiftyRinggit() {
        MoneyOutcome outcome = reservedForAisyah().cancelByCustomer(FRIDAY_10_00);

        assertCustomerGetsBack(outcome, Money.ofRinggit(170), Money.ofRinggit(50));
    }

    @Test
    @Tag("CHANGE-5")
    void fridayNightCancellationRefundsOneHundredSeventy() {
        Reservation reservation = reservedForAisyah();

        MoneyOutcome outcome = reservation.cancelByCustomer(FRIDAY_22_00);

        assertCustomerGetsBack(outcome, Money.ofRinggit(170), Money.ofRinggit(50));
        assertThat(reservation.status()).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(reservation.endCause()).contains(EndCause.CUSTOMER_CANCELLED);
    }

    @Test
    @Tag("CHANGE-5")
    void theCustomerStillPaysOnlyRm50OneSecondBeforeTheJobStarts() {
        MoneyOutcome outcome = reservedForAisyah().cancelByCustomer(saturdayAt(10, 0).minusSeconds(1));

        assertCustomerGetsBack(outcome, Money.ofRinggit(170), Money.ofRinggit(50));
    }

    @Test
    @Tag("CHANGE-5")
    void theFeeIsOneHourForEveryHelperAtTheRateTheCheckoutWasPricedAt() {
        ProviderTerms threeHelpersAtOddRate = ProviderTermsBuilder.kemasHome().rate(Money.ofSen(1001)).activeHelpers(3).build();
        Reservation reservation = Reservation.request(
                Scenes.checkout(aisyah(), threeHelpersAtOddRate, 10, 4, 3), threeHelpersAtOddRate, MONDAY_20_00);
        reservation.accept(MONDAY_20_00.plusSeconds(60));

        MoneyOutcome outcome = reservation.cancelByCustomer(FRIDAY_22_00);

        assertThat(outcome.providerEarning()).isEqualTo(Money.ofSen(3003));
        assertThat(outcome.total()).isEqualTo(reservation.total());
    }

    // Cancelling after the job start

    @Test
    @Tag("CHANGE-6")
    void cancellingAfterJobStartPaysSeventyRinggit() {
        Reservation reservation = reservedForAisyah();

        MoneyOutcome outcome = reservation.cancelByCustomer(saturdayAt(10, 30));

        assertCustomerGetsBack(outcome, Money.ofRinggit(150), Money.ofRinggit(70));
        assertThat(reservation.status()).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(reservation.endedAt()).contains(saturdayAt(10, 30));
    }

    @Test
    @Tag("CHANGE-6")
    void cancellingAtTheJobStartPaysSeventyRinggit() {
        MoneyOutcome outcome = reservedForAisyah().cancelByCustomer(saturdayAt(10, 0));

        assertCustomerGetsBack(outcome, Money.ofRinggit(150), Money.ofRinggit(70));
    }

    @Test
    @Tag("CHANGE-6")
    void aJobThatEndedCanOnlyBeMarkedCompletedNotCancelled() {
        Reservation reservation = reservedForAisyah();

        assertThatThrownBy(() -> reservation.cancelByCustomer(saturdayAt(14, 0)))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("The job has ended, so it can only be marked Completed");
        assertThatThrownBy(() -> reservation.cancelByProvider(saturdayAt(14, 0)))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("The job has ended, so it can only be marked Completed");
        assertThat(reservation.cancelByCustomer(saturdayAt(13, 59)).providerEarning()).isEqualTo(Money.ofRinggit(70));
    }

    // What the customer is told before cancelling

    @Test
    @Tag("CHANGE-5")
    void theQuoteSaysWhatCancellingCostsRightNowAndChangesNothing() {
        Reservation reservation = reservedForAisyah();

        MoneyOutcome onWednesday = reservation.quoteCancellation(WEDNESDAY_10_00);
        MoneyOutcome onFriday = reservation.quoteCancellation(FRIDAY_22_00);
        MoneyOutcome onSaturday = reservation.quoteCancellation(saturdayAt(10, 30));

        assertCustomerGetsBack(onWednesday, Money.ofRinggit(220), Money.ofSen(0));
        assertCustomerGetsBack(onFriday, Money.ofRinggit(170), Money.ofRinggit(50));
        assertCustomerGetsBack(onSaturday, Money.ofRinggit(150), Money.ofRinggit(70));
        assertThat(reservation.status()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(reservation.endedAt()).isEmpty();
        assertThat(reservation.endCause()).isEmpty();
    }

    @Test
    @Tag("CHANGE-4")
    void theQuoteIsWhatCancellingThenCosts() {
        for (Instant now : List.of(WEDNESDAY_10_00, FRIDAY_10_00, FRIDAY_22_00, saturdayAt(10, 30))) {
            Reservation reservation = reservedForAisyah();

            assertThat(reservation.cancelByCustomer(now)).isEqualTo(reservedForAisyah().quoteCancellation(now));
        }
    }

    // The free cancellation cut-off the checkout was started with

    @Test
    @Tag("CHANGE-4")
    void theFreeCancellationCutOffIsTheOneTheCheckoutWasStartedWith() {
        HomaValues twoDays = new HomaValues(
                Duration.ofHours(24),
                Duration.ofHours(1),
                Duration.ofHours(48),
                Duration.ofHours(24),
                List.of(Duration.ZERO));
        Instant thursday10 = saturdayAt(10, 0).minus(Duration.ofHours(48));

        assertCustomerGetsBack(
                reservedWith(twoDays).quoteCancellation(thursday10.minusSeconds(1)), Money.ofRinggit(220), Money.ofSen(0));
        assertCustomerGetsBack(
                reservedWith(twoDays).quoteCancellation(thursday10),
                Money.ofRinggit(170),
                Money.ofRinggit(50));
        assertCustomerGetsBack(
                reservedForAisyah().quoteCancellation(FRIDAY_10_00),
                Money.ofRinggit(170),
                Money.ofRinggit(50));
    }

    @Test
    void moneyOutcomeAlwaysAddsUpToTheTotal() {
        Reservation requested = Reservation.request(Scenes.aisyahsCheckout(), KEMAS_HOME, MONDAY_20_00);
        Instant mondayNine = MONDAY_20_00.plus(Duration.ofHours(1));
        Instant afterTheDeadline = MONDAY_20_00.plus(Duration.ofHours(24));
        List<MoneyOutcome> outcomes = List.of(
                Reservation.request(Scenes.aisyahsCheckout(), KEMAS_HOME, MONDAY_20_00).withdraw(mondayNine),
                Reservation.request(Scenes.aisyahsCheckout(), KEMAS_HOME, MONDAY_20_00).decline(mondayNine),
                requested.expire(afterTheDeadline),
                reservedForAisyah().cancelByCustomer(WEDNESDAY_10_00),
                reservedForAisyah().cancelByCustomer(FRIDAY_22_00),
                reservedForAisyah().cancelByCustomer(saturdayAt(10, 30)),
                reservedForAisyah().cancelByProvider(FRIDAY_20_00),
                reservedForAisyah().complete(saturdayAt(14, 0), List.of("photos/kitchen-after")));

        assertThat(outcomes).allSatisfy(outcome -> assertThat(outcome.total()).isEqualTo(TOTAL));
        assertThat(outcomes)
                .extracting(MoneyOutcome::customerRefund)
                .containsExactly(
                        Money.ofRinggit(220), Money.ofRinggit(220), Money.ofRinggit(220), Money.ofRinggit(220),
                        Money.ofRinggit(170), Money.ofRinggit(150), Money.ofRinggit(220), Money.ofSen(0));
    }

    // When the provider cancels

    @Test
    @Tag("HANDLE-2")
    void providerCancellationRefundsInFull() {
        Reservation reservation = reservedForAisyah();

        MoneyOutcome outcome = reservation.cancelByProvider(FRIDAY_20_00);

        assertCustomerGetsBack(outcome, Money.ofRinggit(220), Money.ofSen(0));
        assertThat(reservation.status()).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(reservation.endCause()).contains(EndCause.PROVIDER_CANCELLED);
        assertThat(reservation.endedAt()).contains(FRIDAY_20_00);
    }

    @Test
    @Tag("HANDLE-2")
    void aProviderCancellationIsFreeForTheCustomerEvenAfterTheJobStarted() {
        MoneyOutcome outcome = reservedForAisyah().cancelByProvider(saturdayAt(10, 30));

        assertCustomerGetsBack(outcome, Money.ofRinggit(220), Money.ofSen(0));
    }

    // Only a Reserved reservation can be cancelled

    @Test
    @Tag("CHANGE-4")
    @Tag("HANDLE-2")
    void providerCannotCancelARequestedReservation() {
        Reservation request = Reservation.request(Scenes.aisyahsCheckout(), KEMAS_HOME, MONDAY_20_00);
        String message = "Only a Reserved reservation can be cancelled. This one is Requested";

        assertThatThrownBy(() -> request.cancelByCustomer(WEDNESDAY_10_00)).hasMessage(message);
        assertThatThrownBy(() -> request.cancelByProvider(WEDNESDAY_10_00)).hasMessage(message);
        assertThatThrownBy(() -> request.quoteCancellation(WEDNESDAY_10_00)).hasMessage(message);
        assertThat(request.status()).isEqualTo(ReservationStatus.REQUESTED);
    }

    @Test
    @Tag("CHANGE-4")
    @Tag("HANDLE-2")
    void aReservationThatEndedCannotBeCancelledAgainOrAnswered() {
        Reservation cancelled = reservedForAisyah();
        cancelled.cancelByCustomer(WEDNESDAY_10_00);
        Reservation completed = reservedForAisyah();
        completed.complete(saturdayAt(14, 0), List.of("photos/kitchen-after"));

        assertThatThrownBy(() -> cancelled.cancelByCustomer(FRIDAY_22_00))
                .hasMessage("Only a Reserved reservation can be cancelled. This one is Cancelled");
        assertThatThrownBy(() -> cancelled.cancelByProvider(FRIDAY_22_00))
                .hasMessage("Only a Reserved reservation can be cancelled. This one is Cancelled");
        assertThatThrownBy(() -> cancelled.accept(WEDNESDAY_10_00)).isInstanceOf(ReservationRuleViolation.class);
        assertThatThrownBy(() -> completed.cancelByCustomer(saturdayAt(14, 0).plusSeconds(1)))
                .hasMessage("Only a Reserved reservation can be cancelled. This one is Completed");
        assertThat(cancelled.status().ended()).isTrue();
        assertThat(cancelled.status().label()).isEqualTo("Cancelled");
        assertThat(cancelled.endCause()).contains(EndCause.CUSTOMER_CANCELLED);
    }

    @Test
    @Tag("CHANGE-4")
    void aCancelledReservationLeavesNoTrailOfAnUnfinishedCancellation() {
        Reservation reservation = reservedForAisyah();
        Reservation refused = reservedForAisyah();
        refused.complete(saturdayAt(14, 0), List.of("photos/kitchen-after"));

        assertThatThrownBy(() -> refused.cancelByProvider(saturdayAt(15, 0))).isInstanceOf(ReservationRuleViolation.class);

        assertThat(refused.endCause()).isEmpty();
        assertThat(reservation.endCause()).isEmpty();
    }
}
