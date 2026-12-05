package com.homa.reservation.domain;

import static com.homa.reservation.domain.Scenes.MONDAY_20_00;
import static com.homa.reservation.domain.Scenes.saturdayAt;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.Money;
import com.homa.reservation.domain.exception.ReservationRuleViolation;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * What Support decides, and what it does to a reservation: a Provider No Show (REPORT-6, REPORT-7), a Customer No Show
 * (REPORT-8) and a suspension (REPORT-11). The Saturday job is 10:00 to 14:00 with two helpers: RM220 in all.
 */
class ReservationSupportEndingTest {

    private static final ProviderTerms PROVIDER = ProviderTermsBuilder.kemasHome().build();
    private static final Money TOTAL = Money.ofRinggit(220);
    private static final Instant SATURDAY_10_10 = saturdayAt(10, 10);
    private static final Instant SUNDAY_09_00 = saturdayAt(10, 0).plus(Duration.ofHours(23));

    private static Reservation requested() {
        return Reservation.request(Scenes.aisyahsCheckout(), PROVIDER, MONDAY_20_00);
    }

    private static Reservation reserved() {
        Reservation reservation = requested();
        reservation.accept(MONDAY_20_00.plus(Duration.ofHours(2)));
        return reservation;
    }

    private static Reservation completed() {
        Reservation reservation = reserved();
        reservation.complete(saturdayAt(14, 30), List.of("photos/kitchen.jpg"));
        return reservation;
    }

    @Test
    @Tag("REPORT-6")
    void confirmedProviderNoShowRefundsInFull() {
        Reservation reservation = reserved();

        MoneyOutcome outcome = reservation.confirmProviderNoShow(SATURDAY_10_10);

        assertThat(reservation.status()).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(reservation.endCause()).contains(EndCause.PROVIDER_NO_SHOW);
        assertThat(outcome.customerRefund()).isEqualTo(TOTAL);
        assertThat(outcome.providerEarning()).isEqualTo(Money.ofSen(0));
    }

    @Test
    @Tag("REPORT-7")
    void completedReservationBecomesCancelledOnConfirmedProviderNoShow() {
        Reservation reservation = completed();

        MoneyOutcome outcome = reservation.confirmProviderNoShow(SUNDAY_09_00);

        assertThat(reservation.status()).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(reservation.endCause()).contains(EndCause.PROVIDER_NO_SHOW);
        assertThat(reservation.endedBeforeStart()).isFalse();
        assertThat(reservation.afterPhotos()).containsExactly("photos/kitchen.jpg");
        assertThat(outcome.customerRefund()).isEqualTo(TOTAL);
    }

    @Test
    @Tag("REPORT-6")
    void aProviderNoShowIsConfirmedOnlyForAJobThatStartedAndWasNotEndedAnotherWay() {
        assertThatThrownBy(() -> reserved().confirmProviderNoShow(saturdayAt(9, 59)))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("The job has not started yet");
        assertThatThrownBy(() -> requested().confirmProviderNoShow(SATURDAY_10_10))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("Only a Reserved or Completed reservation can have a Provider No Show. This one is Requested");
        Reservation withdrawn = requested();
        withdrawn.withdraw(MONDAY_20_00.plus(Duration.ofHours(1)));
        assertThatThrownBy(() -> withdrawn.confirmProviderNoShow(SATURDAY_10_10))
                .isInstanceOf(ReservationRuleViolation.class);
    }

    @Test
    @Tag("REPORT-8")
    void confirmedCustomerNoShowEndsCancelledAndPaysSeventy() {
        Reservation reservation = reserved();

        MoneyOutcome outcome = reservation.confirmCustomerNoShow(SATURDAY_10_10);

        assertThat(reservation.status()).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(reservation.endCause()).contains(EndCause.CUSTOMER_NO_SHOW);
        assertThat(outcome.providerEarning()).isEqualTo(Money.ofRinggit(70));
        assertThat(outcome.customerRefund()).isEqualTo(Money.ofRinggit(150));
        assertThat(outcome.total()).isEqualTo(TOTAL);
    }

    @Test
    @Tag("REPORT-8")
    void aCustomerNoShowIsConfirmedOnlyForAReservedJobThatStarted() {
        assertThatThrownBy(() -> reserved().confirmCustomerNoShow(saturdayAt(9, 59)))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("The job has not started yet");
        assertThatThrownBy(() -> completed().confirmCustomerNoShow(SUNDAY_09_00))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("Only a Reserved reservation can have a Customer No Show. This one is Completed");
    }

    @Test
    @Tag("REPORT-11")
    void suspensionCancelsUnstartedReservationsWithFullRefund() {
        Instant thursday = saturdayAt(10, 0).minus(Duration.ofDays(2));
        Reservation requested = requested();
        Reservation reserved = reserved();

        MoneyOutcome forRequested = requested.stopForSuspension(thursday);
        MoneyOutcome forReserved = reserved.stopForSuspension(thursday);

        for (Reservation reservation : List.of(requested, reserved)) {
            assertThat(reservation.status()).isEqualTo(ReservationStatus.CANCELLED);
            assertThat(reservation.endCause()).contains(EndCause.SUSPENDED);
            assertThat(reservation.endedBeforeStart()).isTrue();
        }
        assertThat(forRequested.customerRefund()).isEqualTo(TOTAL);
        assertThat(forReserved.customerRefund()).isEqualTo(TOTAL);
        assertThat(forReserved.providerEarning()).isEqualTo(Money.ofSen(0));
    }

    @Test
    @Tag("REPORT-11")
    void suspensionStopsAJobInProgressWithFullRefund() {
        Reservation reservation = reserved();

        MoneyOutcome outcome = reservation.stopForSuspension(saturdayAt(11, 0));

        assertThat(reservation.status()).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(reservation.endedBeforeStart()).isFalse();
        assertThat(outcome.customerRefund()).isEqualTo(TOTAL);
    }

    @Test
    @Tag("REPORT-11")
    void aCompletedOrEndedReservationIsNotStoppedBySuspension() {
        assertThatThrownBy(() -> completed().stopForSuspension(SUNDAY_09_00))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("Only a Requested or Reserved reservation is stopped by a suspension. This one is Completed");
    }
}
