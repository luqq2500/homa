package com.homa.reservation.domain;

import static com.homa.reservation.domain.ReservationFixtures.MONDAY_20_00;
import static com.homa.reservation.domain.ReservationFixtures.at;
import static com.homa.reservation.domain.ReservationFixtures.requested;
import static com.homa.reservation.domain.ReservationFixtures.reserved;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import com.homa.reservation.domain.Reservation.Cause;
import com.homa.reservation.domain.Reservation.Status;
import com.homa.reservation.domain.exception.RuleViolation;
import java.lang.reflect.RecordComponent;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ReservationTest {

    private static final Money TOTAL = Money.ofSen(22000);

    private static void assertRefused(String rule, Runnable action) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo(rule));
    }

    private static Reservation instantReservation() {
        ProviderTerms instant = ReservationFixtures.terms("instant", AcceptancePolicy.INSTANT, 2500, 2000, 2, 1);
        return Reservation.requested(ReservationFixtures.checkoutWith(instant, ReservationFixtures.SATURDAY_10_TO_14, 2, at(7, 19, 58)), MONDAY_20_00);
    }

    // ---- Requested, Reserved (RES-12 to RES-16) -----------------------------------------------------------------

    @Test
    @Tag("RES-12")
    void instantIsReservedAsSoonAsRequested() {
        Reservation reservation = instantReservation();

        assertThat(reservation.status()).isEqualTo(Status.RESERVED);
        assertThat(reservation.reservedAt()).isEqualTo(MONDAY_20_00);
        assertThat(reservation.requestedAt()).isEqualTo(MONDAY_20_00);
    }

    @Test
    @Tag("RES-7")
    void aRequestStartsRequestedWithNothingEndedOrOwed() {
        Reservation reservation = requested();

        assertThat(reservation.status()).isEqualTo(Status.REQUESTED);
        assertThat(reservation.id()).isEqualTo("res-1");
        assertThat(reservation.requestedAt()).isEqualTo(MONDAY_20_00);
        assertThat(reservation.reservedAt()).isNull();
        assertThat(reservation.endedAt()).isNull();
        assertThat(reservation.cause()).isNull();
        assertThat(reservation.outcome()).isNull();
        assertThat(reservation.isOpen()).isTrue();
        assertThat(reservation.total()).isEqualTo(TOTAL);
        assertThat(reservation.openReports()).isZero();
        assertThat(reservation.anonymised()).isFalse();
    }

    @Test
    @Tag("RES-13")
    void requestIsReservedWhenAcceptedByDeadline() {
        // Kemas Home accepts on Monday 22:00, and Aisyah's reservation is Reserved.
        Reservation reserved = requested().accept(at(7, 22, 0));

        assertThat(reserved.status()).isEqualTo(Status.RESERVED);
        assertThat(reserved.reservedAt()).isEqualTo(at(7, 22, 0));
        assertThat(reserved.isOpen()).isTrue();
    }

    @Test
    @Tag("RES-13")
    @Tag("Until")
    void cannotBeAcceptedAtOrAfterDeadline() {
        Reservation requested = requested();

        assertThat(requested.accept(at(8, 19, 59, 59)).status()).isEqualTo(Status.RESERVED);
        assertRefused("RES-14", () -> requested.accept(at(8, 20, 0)));
        assertRefused("RES-14", () -> requested.accept(at(8, 21, 0)));
    }

    @Test
    @Tag("RES-14")
    void acceptanceDeadlineIs24HoursAfterRequest() {
        // A Monday 20:00 request has until Tuesday 20:00.
        assertThat(requested().acceptanceDeadline()).isEqualTo(at(8, 20, 0));
    }

    @Test
    @Tag("RES-14")
    void acceptanceDeadlineIsOneHourBeforeStartWhenEarlier() {
        // A Saturday 7:00 request for 10:00 has until 9:00.
        Checkout checkout = ReservationFixtures.checkoutWith(ReservationFixtures.kemasHome(), ReservationFixtures.SATURDAY_10_TO_14, 2, at(12, 7, 0));

        assertThat(Reservation.requested(checkout, at(12, 7, 0)).acceptanceDeadline()).isEqualTo(at(12, 9, 0));
    }

    @Test
    @Tag("RES-15")
    void unacceptedRequestExpiresWithFullRefund() {
        // Kemas Home doesn't respond by Tuesday 20:00: Aisyah gets RM220 back.
        Reservation expired = requested().expire(at(8, 20, 0));

        assertThat(expired.status()).isEqualTo(Status.EXPIRED);
        assertThat(expired.cause()).isEqualTo(Cause.EXPIRED);
        assertThat(expired.outcome()).isEqualTo(MoneyOutcome.fullRefund(TOTAL));
        assertThat(expired.endedAt()).isEqualTo(at(8, 20, 0));
        assertThat(expired.isOpen()).isFalse();
    }

    @Test
    @Tag("RES-15")
    void aRequestStillWithinItsDeadlineDoesNotExpire() {
        assertRefused("RES-15", () -> requested().expire(at(8, 19, 59, 59)));
        assertRefused("RES-15", () -> reserved().expire(at(8, 21, 0)));
    }

    @Test
    @Tag("RES-16")
    void declinedRequestRefundsInFull() {
        Reservation declined = requested().decline(at(7, 21, 0));

        assertThat(declined.status()).isEqualTo(Status.DECLINED);
        assertThat(declined.cause()).isEqualTo(Cause.DECLINED_BY_PROVIDER);
        assertThat(declined.outcome()).isEqualTo(MoneyOutcome.fullRefund(TOTAL));
        assertRefused("RES-16", () -> reserved().decline(at(7, 23, 0)));
    }

    @Test
    @Tag("RES-17")
    void holdsTheHelperCountThatMustArriveByJobStart() {
        Reservation reservation = reserved();

        assertThat(reservation.checkout().helpers()).isEqualTo(2);
        assertThat(reservation.jobTime().start()).isEqualTo(at(12, 10, 0));
    }

    // ---- completion (RES-18 to RES-21) --------------------------------------------------------------------------

    @Test
    @Tag("RES-18")
    void customerPaysBookedHoursWhenTeamFinishesEarly() {
        // The team finishes at 13:30: Aisyah pays for 4 hours. The provider marks Completed after the job end.
        Reservation completed = reserved().complete(at(12, 14, 0), List.of("photo-1"));

        assertThat(completed.outcome()).isEqualTo(MoneyOutcome.fullPayout(TOTAL));
        assertThat(completed.outcome().earnedByProvider()).isEqualTo(TOTAL);
        assertThat(completed.outcome().refundToCustomer()).isEqualTo(Money.ofSen(0));
    }

    @Test
    @Tag("RES-19")
    void completedOnlyAfterJobEnd() {
        Reservation reserved = reserved();

        assertRefused("RES-19", () -> reserved.complete(at(12, 13, 59, 59), List.of("photo-1")));
        Reservation completed = reserved.complete(at(12, 14, 0), List.of("photo-1", "photo-2"));
        assertThat(completed.status()).isEqualTo(Status.COMPLETED);
        assertThat(completed.cause()).isEqualTo(Cause.COMPLETED);
        assertThat(completed.completionMedia()).containsExactly("photo-1", "photo-2");
        assertThat(completed.endedAt()).isEqualTo(at(12, 14, 0));
        assertRefused("RES-19", () -> requested().complete(at(12, 14, 0), List.of("photo-1")));
    }

    @Test
    @Tag("RES-19")
    void refusesCompletionWithoutLiveMedia() {
        assertRefused("RES-19", () -> reserved().complete(at(12, 14, 0), List.of()));
    }

    @Test
    @Tag("RES-21")
    void remindsAtJobEndAndTwoHoursLater() {
        // Kemas Home is reminded at 14:00 and 16:00.
        Reservation reservation = reserved();

        assertThat(reservation.completionReminderDue(at(12, 13, 59))).isFalse();
        assertThat(reservation.completionReminderDue(at(12, 14, 0))).isTrue();

        Reservation reminded = reservation.completionReminderSent();
        assertThat(reminded.completionRemindersSent()).isEqualTo(1);
        assertThat(reminded.completionReminderDue(at(12, 15, 59))).isFalse();
        assertThat(reminded.completionReminderDue(at(12, 16, 0))).isTrue();
        assertThat(reminded.completionReminderSent().completionReminderDue(at(12, 18, 0))).isFalse();
    }

    @Test
    @Tag("RES-21")
    void noReminderOnceCompletedOrBeforeItIsReserved() {
        assertThat(reserved().complete(at(12, 14, 0), List.of("p")).completionReminderDue(at(12, 16, 0))).isFalse();
        assertThat(requested().completionReminderDue(at(12, 16, 0))).isFalse();
    }

    // ---- no edits, withdrawing, cancelling (CNL-1 to CNL-10) -----------------------------------------------------

    @Test
    @Tag("CNL-1")
    void termsCannotChangeOnceRequested() {
        Checkout original = requested().checkout();
        List<Reservation> afterEveryTransition = List.of(
                requested().accept(at(7, 22, 0)),
                requested().decline(at(7, 22, 0)),
                requested().expire(at(8, 20, 0)),
                requested().withdraw(at(7, 22, 0)),
                reserved().cancelByCustomer(at(9, 12, 0)),
                reserved().cancelByProvider(at(9, 12, 0)),
                reserved().complete(at(12, 14, 0), List.of("p")),
                reserved().providerNoShowConfirmed(at(12, 11, 0)),
                reserved().customerNoShowConfirmed(at(12, 11, 0)),
                reserved().cancelBecauseProviderIsSuspended(at(9, 12, 0)),
                reserved().completionReminderSent().reportOpened().reportResolved());

        assertThat(afterEveryTransition).allSatisfy(r -> assertThat(r.checkout()).isEqualTo(original));
        assertThat(Arrays.stream(Reservation.class.getRecordComponents()).map(RecordComponent::getName))
                .as("a reservation has no job details of its own to edit; they live in its checkout")
                .doesNotContain("jobTime", "helpers", "jobs", "total");
    }

    @Test
    @Tag("CNL-2")
    void withdrawnRequestRefundsInFull() {
        // Aisyah withdraws on Monday 21:00 and gets RM220 back.
        Reservation withdrawn = requested().withdraw(at(7, 21, 0));

        assertThat(withdrawn.status()).isEqualTo(Status.WITHDRAWN);
        assertThat(withdrawn.cause()).isEqualTo(Cause.WITHDRAWN_BY_CUSTOMER);
        assertThat(withdrawn.outcome()).isEqualTo(MoneyOutcome.fullRefund(TOTAL));
        assertRefused("CNL-2", () -> reserved().withdraw(at(7, 23, 0)));
    }

    @Test
    @Tag("CNL-3")
    void firstRecordedOfWithdrawalAndAcceptanceWins() {
        // Kemas Home accepts at 21:02:10 and Aisyah withdraws at 21:02:12: the reservation is Reserved.
        Reservation accepted = requested().accept(at(7, 21, 2, 10));
        assertRefused("CNL-2", () -> accepted.withdraw(at(7, 21, 2, 12)));
        // She can still cancel for free (CNL-4).
        assertThat(accepted.cancellationOutcome(at(7, 21, 3)).refundToCustomer()).isEqualTo(TOTAL);

        // The other way round, the acceptance is too late.
        Reservation withdrawn = requested().withdraw(at(7, 21, 2, 10));
        assertRefused("CNL-3", () -> withdrawn.accept(at(7, 21, 2, 12)));
    }

    @Test
    @Tag("CNL-4")
    void cancellingMoreThan24HoursBeforeStartIsFree() {
        // Aisyah cancels on Wednesday and gets RM220 back.
        Reservation cancelled = reserved().cancelByCustomer(at(9, 12, 0));

        assertThat(cancelled.status()).isEqualTo(Status.CANCELLED);
        assertThat(cancelled.cause()).isEqualTo(Cause.CANCELLED_BY_CUSTOMER);
        assertThat(cancelled.outcome()).isEqualTo(MoneyOutcome.fullRefund(TOTAL));
        assertThat(reserved().cancellationOutcome(at(11, 9, 59, 59)).earnedByProvider()).isEqualTo(Money.ofSen(0));
    }

    @Test
    @Tag("CNL-4")
    @Tag("Until")
    void cancellingAtExactly24HoursBeforeStartIsNotFree() {
        // At Friday 10:00 exactly, cancelling is no longer free: Aisyah pays RM50.
        MoneyOutcome outcome = reserved().cancellationOutcome(at(11, 10, 0));

        assertThat(outcome.earnedByProvider()).isEqualTo(Money.ofSen(5000));
        assertThat(outcome.refundToCustomer()).isEqualTo(Money.ofSen(17000));
    }

    @Test
    @Tag("CNL-5")
    void cancellingWithin24HoursPaysBaseCancellationFee() {
        // Aisyah cancels on Friday 22:00, pays RM50 and gets RM170 back.
        Reservation cancelled = reserved().cancelByCustomer(at(11, 22, 0));

        assertThat(cancelled.outcome()).isEqualTo(new MoneyOutcome(Money.ofSen(17000), Money.ofSen(5000)));
        assertThat(reserved().cancellationOutcome(at(12, 9, 59, 59)).earnedByProvider()).isEqualTo(Money.ofSen(5000));
    }

    @Test
    @Tag("CNL-6")
    void cancellingAfterStartPaysBasePlusTravelFee() {
        // Aisyah stops the job at 10:30, pays 50 + 20 = RM70 and gets RM150 back.
        Reservation cancelled = reserved().cancelByCustomer(at(12, 10, 30));

        assertThat(cancelled.outcome()).isEqualTo(new MoneyOutcome(Money.ofSen(15000), Money.ofSen(7000)));
        assertThat(reserved().cancellationOutcome(at(12, 10, 0)).earnedByProvider()).isEqualTo(Money.ofSen(7000));
        assertThat(reserved().cancellationOutcome(at(12, 13, 59, 59)).earnedByProvider()).isEqualTo(Money.ofSen(7000));
    }

    @Test
    @Tag("CNL-8")
    void customerCannotCancelAfterJobEnd() {
        // At Saturday 15:00 Aisyah can no longer cancel.
        assertRefused("CNL-8", () -> reserved().cancelByCustomer(at(12, 14, 0)));
        assertRefused("CNL-8", () -> reserved().cancelByCustomer(at(12, 15, 0)));
    }

    @Test
    @Tag("CNL-4")
    void onlyAReservedReservationIsCancelledByTheCustomer() {
        assertRefused("CNL-4", () -> requested().cancelByCustomer(at(9, 12, 0)));
        assertRefused("CNL-4", () -> reserved().cancelByCustomer(at(9, 12, 0)).cancelByCustomer(at(9, 13, 0)));
    }

    @Test
    @Tag("CNL-10")
    void providerCancellationRefundsInFull() {
        // Kemas Home cancels on Friday 20:00: Aisyah gets RM220 back.
        Reservation cancelled = reserved().cancelByProvider(at(11, 20, 0));

        assertThat(cancelled.status()).isEqualTo(Status.CANCELLED);
        assertThat(cancelled.cause()).isEqualTo(Cause.CANCELLED_BY_PROVIDER);
        assertThat(cancelled.outcome()).isEqualTo(MoneyOutcome.fullRefund(TOTAL));
        assertRefused("CNL-10", () -> requested().cancelByProvider(at(11, 20, 0)));
        assertRefused("CNL-10", () -> reserved().cancelByProvider(at(12, 14, 0)));
        assertThat(reserved().cancelByProvider(at(12, 13, 59, 59)).status()).isEqualTo(Status.CANCELLED);
    }

    // ---- reports and suspensions (RPT-6, RPT-7, RPT-10, RPT-13) ---------------------------------------------------

    @Test
    @Tag("RPT-6")
    void confirmedProviderNoShowRefundsInFull() {
        Reservation cancelled = reserved().providerNoShowConfirmed(at(12, 10, 10));

        assertThat(cancelled.status()).isEqualTo(Status.CANCELLED);
        assertThat(cancelled.cause()).isEqualTo(Cause.PROVIDER_NO_SHOW);
        assertThat(cancelled.outcome()).isEqualTo(MoneyOutcome.fullRefund(TOTAL));
        assertRefused("RPT-6", () -> requested().providerNoShowConfirmed(at(12, 10, 10)));
    }

    @Test
    @Tag("RPT-7")
    void providerNoShowCancelsEvenAfterCompleted() {
        // Kemas Home never came but marked the reservation Completed. Aisyah reports on Sunday, and Support confirms.
        Reservation completed = reserved().complete(at(12, 14, 0), List.of("old-photo"));

        Reservation cancelled = completed.providerNoShowConfirmed(at(13, 9, 0));

        assertThat(cancelled.status()).isEqualTo(Status.CANCELLED);
        assertThat(cancelled.outcome()).isEqualTo(MoneyOutcome.fullRefund(TOTAL));
        assertThat(cancelled.completionMedia()).containsExactly("old-photo");
    }

    @Test
    @Tag("RPT-10")
    void customerNoShowCancelsWithBasePlusTravelFee() {
        // Aisyah pays RM70 and gets RM150 back.
        Reservation cancelled = reserved().customerNoShowConfirmed(at(12, 10, 10));

        assertThat(cancelled.status()).isEqualTo(Status.CANCELLED);
        assertThat(cancelled.cause()).isEqualTo(Cause.CUSTOMER_NO_SHOW);
        assertThat(cancelled.outcome()).isEqualTo(new MoneyOutcome(Money.ofSen(15000), Money.ofSen(7000)));
        assertRefused("RPT-10", () -> requested().customerNoShowConfirmed(at(12, 10, 10)));
        assertRefused("RPT-10", () -> reserved().complete(at(12, 14, 0), List.of("p")).customerNoShowConfirmed(at(12, 15, 0)));
    }

    @Test
    @Tag("RPT-13")
    void suspensionCancelsNotStartedReservationWithFullRefund() {
        // Kemas Home is suspended on Thursday: Aisyah's Saturday reservation is cancelled and she gets RM220 back.
        for (Reservation open : List.of(requested(), reserved())) {
            Reservation cancelled = open.cancelBecauseProviderIsSuspended(at(10, 9, 0));

            assertThat(cancelled.status()).isEqualTo(Status.CANCELLED);
            assertThat(cancelled.cause()).isEqualTo(Cause.PROVIDER_SUSPENDED);
            assertThat(cancelled.outcome()).isEqualTo(MoneyOutcome.fullRefund(TOTAL));
        }
    }

    @Test
    @Tag("RPT-13")
    void suspensionStopsJobInProgressWithFullRefund() {
        Reservation stopped = reserved().cancelBecauseProviderIsSuspended(at(12, 11, 0));

        assertThat(stopped.status()).isEqualTo(Status.CANCELLED);
        assertThat(stopped.outcome()).isEqualTo(MoneyOutcome.fullRefund(TOTAL));
    }

    @Test
    @Tag("RPT-13")
    void suspensionLeavesAnEndedReservationAlone() {
        assertRefused("RPT-13", () -> reserved().cancelBecauseProviderIsSuspended(at(12, 14, 0)));
        assertRefused("RPT-13", () -> reserved().complete(at(12, 14, 0), List.of("p")).cancelBecauseProviderIsSuspended(at(12, 15, 0)));
        assertRefused("RPT-13", () -> requested().withdraw(at(7, 21, 0)).cancelBecauseProviderIsSuspended(at(8, 9, 0)));
    }

    // ---- what the provider sees (RES-31) -------------------------------------------------------------------------

    @Test
    @Tag("RES-31")
    void requestedShowsNameAndCityOnly() {
        // On Monday 20:00 Azman sees "Aisyah, Salak Tinggi".
        CustomerDetailsForProvider details = requested().customerDetailsForProvider();

        assertThat(details.name()).isEqualTo("Aisyah");
        assertThat(details.city()).isEqualTo("Salak Tinggi");
        assertThat(details.address()).isNull();
        assertThat(details.arrivalNote()).isNull();
    }

    @Test
    @Tag("RES-31")
    void reservedShowsFullAddressAndArrivalNote() {
        for (Reservation visible : List.of(reserved(), reserved().complete(at(12, 14, 0), List.of("p")))) {
            CustomerDetailsForProvider details = visible.customerDetailsForProvider();

            assertThat(details.name()).isEqualTo("Aisyah");
            assertThat(details.address()).isEqualTo("12 Jalan Salak, Salak Tinggi");
            assertThat(details.arrivalNote()).isEqualTo("Guardhouse: say unit B-12-3");
        }
        assertThat(requested().withdraw(at(7, 21, 0)).customerDetailsForProvider().address()).isNull();
        assertThat(reserved().cancelByCustomer(at(9, 12, 0)).customerDetailsForProvider().address()).isNull();
    }

    @Test
    @Tag("RES-31")
    void neverShowsPhoneNumber() {
        assertThat(Arrays.stream(CustomerDetailsForProvider.class.getRecordComponents()).map(RecordComponent::getName))
                .containsExactly("name", "city", "address", "arrivalNote");
        assertThat(Arrays.stream(CustomerDetails.class.getRecordComponents()).map(RecordComponent::getName)).noneMatch(n -> n.toLowerCase().contains("phone"));
    }

    // ---- Protection Window, reports, personal data -----------------------------------------------------------------

    @Test
    @Tag("Protection Window")
    void protectionWindowRunsFromJobStartToTwentyFourHoursAfterJobEnd() {
        // Saturday 10:00 -> Sunday 14:00.
        assertThat(reserved().protectionWindow()).isEqualTo(new TimeInterval(at(12, 10, 0), at(13, 14, 0)));
        assertThat(reserved().protectionWindow().contains(at(13, 14, 0))).isFalse();
    }

    @Test
    @Tag("Compliance list")
    void anOpenReportIsCountedUntilItIsResolved() {
        Reservation reported = reserved().reportOpened().reportOpened();

        assertThat(reported.openReports()).isEqualTo(2);
        assertThat(reported.reportResolved().openReports()).isEqualTo(1);
        assertThat(reserved().reportResolved().openReports()).as("never below zero").isZero();
    }

    @Test
    @Tag("Compliance list")
    void anonymisingClearsPersonalDataAndKeepsIdsAndMoney() {
        Reservation completed = reserved().complete(at(12, 14, 0), List.of("kitchen-photo"));

        Reservation anonymised = completed.anonymise();

        assertThat(anonymised.anonymised()).isTrue();
        assertThat(anonymised.checkout().customer().name()).isNull();
        assertThat(anonymised.checkout().customer().address()).isNull();
        assertThat(anonymised.checkout().customer().arrivalNote()).isNull();
        assertThat(anonymised.completionMedia()).isEmpty();
        assertThat(anonymised.checkout().customer().customerId()).isEqualTo("aisyah");
        assertThat(anonymised.checkout().customer().city()).isEqualTo("Salak Tinggi");
        assertThat(anonymised.id()).isEqualTo("res-1");
        assertThat(anonymised.total()).isEqualTo(TOTAL);
        assertThat(anonymised.outcome()).isEqualTo(completed.outcome());
        assertThat(anonymised.status()).isEqualTo(Status.COMPLETED);
        assertThat(anonymised.checkout().jobTime()).isEqualTo(completed.checkout().jobTime());
        assertThat(anonymised.checkout().jobs()).isEqualTo(completed.checkout().jobs());
        assertThat(anonymised.checkout().helpers()).isEqualTo(2);
        assertThat(anonymised.checkout().hoursFee()).isEqualTo(Money.ofSen(20000));
        assertThat(anonymised.checkout().startedAt()).isEqualTo(completed.checkout().startedAt());
        assertThat(anonymised.checkout().values()).isEqualTo(completed.checkout().values());
        assertThat(anonymised.checkout().terms()).isEqualTo(completed.checkout().terms());
        assertThat(anonymised.openReports()).isEqualTo(completed.openReports());
        assertThat(anonymised.completionRemindersSent()).isEqualTo(completed.completionRemindersSent());
    }

    @Test
    @Tag("RES-8")
    void aReservationKeepsTheSetOfJobsAndHelpersItWasMadeWith() {
        Reservation reservation = requested();

        assertThat(reservation.checkout().jobs()).isEqualTo(Set.of("kitchen cleaning", "laundry folding"));
        assertThat(reservation.jobTime()).isEqualTo(ReservationFixtures.SATURDAY_10_TO_14);
        assertThat(reservation.protectionWindow().start()).isEqualTo(reservation.jobTime().start());
        assertThat(Duration.between(reservation.jobTime().start(), reservation.jobTime().end())).isEqualTo(Duration.ofHours(4));
        Instant requestedAt = reservation.requestedAt();
        assertThat(reservation.accept(at(7, 22, 0)).requestedAt()).isEqualTo(requestedAt);
        assertThat(reservation.accept(at(7, 22, 0)).acceptanceDeadline()).isEqualTo(reservation.acceptanceDeadline());
    }
}
