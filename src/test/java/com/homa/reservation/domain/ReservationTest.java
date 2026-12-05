package com.homa.reservation.domain;

import static com.homa.reservation.domain.Scenes.MONDAY_20_00;
import static com.homa.reservation.domain.Scenes.aisyah;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.Money;
import com.homa.reservation.domain.exception.CannotReserve;
import com.homa.reservation.domain.exception.ReservationRuleViolation;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ReservationTest {

    private static final Instant MONDAY_22_00 = MONDAY_20_00.plus(Duration.ofHours(2));
    private static final Instant TUESDAY_20_00 = MONDAY_20_00.plus(Duration.ofHours(24));
    private static final ProviderTerms KEMAS_HOME = ProviderTermsBuilder.kemasHome().build();

    private static Reservation requestedByAisyah() {
        return Reservation.request(Scenes.aisyahsCheckout(), KEMAS_HOME, MONDAY_20_00);
    }

    // Requested, and Reserved

    @Test
    @Tag("RES-8")
    void whenTheCustomersPaymentIsConfirmedOnMondayAtEightHerReservationIsRequested() {
        Reservation reservation = requestedByAisyah();

        assertThat(reservation.status()).isEqualTo(ReservationStatus.REQUESTED);
        assertThat(reservation.requestedAt()).isEqualTo(MONDAY_20_00);
        assertThat(reservation.endedAt()).isEmpty();
        assertThat(reservation.total()).isEqualTo(Money.ofRinggit(220));
        assertThat(reservation.version()).isZero();
    }

    @Test
    @Tag("RES-8")
    void theReservationHasTheSameIdAsTheCheckoutItCameFrom() {
        Checkout checkout = Scenes.aisyahsCheckout();

        Reservation reservation = Reservation.request(checkout, KEMAS_HOME, MONDAY_20_00);

        assertThat(reservation.id()).isEqualTo(checkout.id());
        assertThat(reservation.checkout()).isSameAs(checkout);
    }

    @Test
    @Tag("RES-14")
    void instantReservationIsReservedTheMomentItIsRequested() {
        ProviderTerms instant = ProviderTermsBuilder.kemasHome().instant().build();
        Checkout checkout = Scenes.checkout(aisyah(), instant, 10, 4, 2);

        Reservation reservation = Reservation.request(checkout, instant, MONDAY_20_00);

        assertThat(reservation.status()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(reservation.acceptanceDeadline()).isEmpty();
    }

    @Test
    @Tag("RES-15")
    void acceptanceBeforeTheDeadlineReservesIt() {
        Reservation reservation = requestedByAisyah();

        reservation.accept(MONDAY_22_00);

        assertThat(reservation.status()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(reservation.endedAt()).isEmpty();
    }

    @Test
    @Tag("RES-15")
    void theProviderCanStillAcceptOneSecondBeforeTheDeadline() {
        Reservation reservation = requestedByAisyah();

        reservation.accept(TUESDAY_20_00.minusSeconds(1));

        assertThat(reservation.status()).isEqualTo(ReservationStatus.RESERVED);
    }

    @Test
    @Tag("RES-15")
    @Tag("RES-16")
    void acceptanceAtTheDeadlineIsRefused() {
        Reservation reservation = requestedByAisyah();

        assertThatThrownBy(() -> reservation.accept(TUESDAY_20_00))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("The deadline to answer this reservation has been reached");
        assertThatThrownBy(() -> reservation.accept(TUESDAY_20_00.plusSeconds(1)))
                .isInstanceOf(ReservationRuleViolation.class);
        assertThat(reservation.status()).isEqualTo(ReservationStatus.REQUESTED);
    }

    @Test
    @Tag("RES-15")
    void aReservationThatIsAlreadyReservedCannotBeAcceptedAgain() {
        Reservation reservation = requestedByAisyah();
        reservation.accept(MONDAY_22_00);

        assertThatThrownBy(() -> reservation.accept(MONDAY_22_00))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("Only a Requested reservation can be accepted. This one is Reserved");
    }

    // The deadline

    @Test
    @Tag("RES-16")
    void acceptanceDeadlineIsTuesdayTwentyHundred() {
        assertThat(requestedByAisyah().acceptanceDeadline()).contains(TUESDAY_20_00);
    }

    @Test
    @Tag("RES-16")
    void shortNoticeDeadlineIsOneHourBeforeStart() {
        Instant saturdaySeven = Scenes.saturdayAt(7, 0);
        Checkout checkout = Checkout.start(
                ReservationId.generate(), aisyah(), KEMAS_HOME, java.util.Set.of("kitchen cleaning"), Scenes.SATURDAY,
                java.time.LocalTime.of(10, 0), Duration.ofHours(4), 2, HomaValues.current(), saturdaySeven);

        Reservation reservation = Reservation.request(checkout, KEMAS_HOME, saturdaySeven);

        assertThat(reservation.acceptanceDeadline()).contains(Scenes.saturdayAt(9, 0));
    }

    @Test
    @Tag("RES-16")
    void theDeadlineIsTheEarlierOfTheTwoWhicheverOneThatIs() {
        Instant fridaySix = Scenes.saturdayAt(10, 0).minus(Duration.ofHours(16));
        Checkout checkout = Scenes.checkout(aisyah(), KEMAS_HOME, 10, 4, 2);

        Reservation sixteenHoursAhead = Reservation.request(checkout, KEMAS_HOME, fridaySix);

        // 24 hours after Friday 18:00 is Saturday 18:00, but the job starts at 10:00, so 09:00 comes first.
        assertThat(sixteenHoursAhead.acceptanceDeadline()).contains(Scenes.saturdayAt(9, 0));
    }

    @Test
    @Tag("RES-16")
    void theDeadlineUsesTheHomaValuesTheCheckoutWasStartedWith() {
        HomaValues longerWindow = new HomaValues(
                Duration.ofHours(48), Duration.ofHours(1), Duration.ofHours(24), Duration.ofHours(24), java.util.List.of());
        Checkout checkout = Checkout.start(
                ReservationId.generate(), aisyah(), KEMAS_HOME, java.util.Set.of("kitchen cleaning"), Scenes.SATURDAY,
                java.time.LocalTime.of(10, 0), Duration.ofHours(4), 2, longerWindow, MONDAY_20_00);

        Reservation reservation = Reservation.request(checkout, KEMAS_HOME, MONDAY_20_00);

        assertThat(reservation.acceptanceDeadline()).contains(MONDAY_20_00.plus(Duration.ofHours(48)));
    }

    // Expiring

    @Test
    @Tag("RES-17")
    void theProviderDoesNotRespondByTuesdayEightPmSoTheRequestExpiresAndTheCustomerGetsRm220Back() {
        Reservation reservation = requestedByAisyah();

        MoneyOutcome outcome = reservation.expire(TUESDAY_20_00);

        assertThat(reservation.status()).isEqualTo(ReservationStatus.EXPIRED);
        assertThat(reservation.endedAt()).contains(TUESDAY_20_00);
        assertThat(outcome.customerRefund()).isEqualTo(Money.ofRinggit(220));
        assertThat(outcome.providerEarning()).isEqualTo(Money.ofSen(0));
    }

    @Test
    @Tag("RES-17")
    void requestCannotExpireBeforeItsDeadline() {
        Reservation reservation = requestedByAisyah();

        assertThatThrownBy(() -> reservation.expire(TUESDAY_20_00.minus(Duration.ofMinutes(1))))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("The deadline to accept this reservation has not been reached yet");
        assertThat(reservation.status()).isEqualTo(ReservationStatus.REQUESTED);
    }

    @Test
    @Tag("RES-17")
    void aReservationThatWasAcceptedInTimeDoesNotExpire() {
        Reservation reservation = requestedByAisyah();
        reservation.accept(MONDAY_22_00);

        assertThatThrownBy(() -> reservation.expire(TUESDAY_20_00.plusSeconds(1)))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("Only a Requested reservation can be expired. This one is Reserved");
    }

    // Declining and withdrawing

    @Test
    @Tag("HANDLE-1")
    void decliningARequestedReservationRefundsInFull() {
        Reservation reservation = requestedByAisyah();

        MoneyOutcome outcome = reservation.decline(MONDAY_22_00);

        assertThat(reservation.status()).isEqualTo(ReservationStatus.DECLINED);
        assertThat(reservation.endedAt()).contains(MONDAY_22_00);
        assertThat(outcome).isEqualTo(MoneyOutcome.fullRefund(Money.ofRinggit(220)));
    }

    @Test
    @Tag("HANDLE-1")
    void reservedReservationCannotBeDeclined() {
        Reservation reservation = requestedByAisyah();
        reservation.accept(MONDAY_22_00);

        assertThatThrownBy(() -> reservation.decline(MONDAY_22_00))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("Only a Requested reservation can be declined. This one is Reserved");
    }

    @Test
    @Tag("HANDLE-1")
    @Tag("RES-17")
    void declineAtTheDeadlineIsRefused() {
        Reservation reservation = requestedByAisyah();

        assertThatThrownBy(() -> reservation.decline(TUESDAY_20_00))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("The deadline to answer this reservation has been reached");
        assertThat(reservation.status()).isEqualTo(ReservationStatus.REQUESTED);
        assertThat(reservation.expire(TUESDAY_20_00).customerRefund()).isEqualTo(Money.ofRinggit(220));
    }

    @Test
    @Tag("CHANGE-2")
    void withdrawingARequestedReservationRefundsInFull() {
        Reservation reservation = requestedByAisyah();
        Instant mondayNine = MONDAY_20_00.plus(Duration.ofHours(1));

        MoneyOutcome outcome = reservation.withdraw(mondayNine);

        assertThat(reservation.status()).isEqualTo(ReservationStatus.WITHDRAWN);
        assertThat(reservation.endedAt()).contains(mondayNine);
        assertThat(outcome.customerRefund()).isEqualTo(Money.ofRinggit(220));
        assertThat(outcome.providerEarning()).isEqualTo(Money.ofSen(0));
        assertThat(outcome.total()).isEqualTo(reservation.total());
    }

    @Test
    @Tag("CHANGE-2")
    @Tag("CHANGE-3")
    void reservedReservationCannotBeWithdrawn() {
        Reservation reservation = requestedByAisyah();
        Instant acceptedAt = MONDAY_22_00.plusSeconds(130);
        reservation.accept(acceptedAt);

        assertThatThrownBy(() -> reservation.withdraw(acceptedAt.plusSeconds(2)))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("Only a Requested reservation can be withdrawn. This one is Reserved");
        assertThat(reservation.status()).isEqualTo(ReservationStatus.RESERVED);
    }

    // The first change recorded wins

    @Test
    @Tag("CHANGE-3")
    void whenTheProviderAcceptsFirstTheCustomersWithdrawalFindsAReservedReservation() {
        Reservation reservation = requestedByAisyah();
        reservation.accept(MONDAY_22_00);

        assertThatThrownBy(() -> reservation.withdraw(MONDAY_22_00.plusSeconds(2)))
                .isInstanceOf(ReservationRuleViolation.class);

        assertThat(reservation.status()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(reservation.endedAt()).isEmpty();
    }

    @Test
    @Tag("CHANGE-3")
    void whenTheCustomerWithdrawsFirstTheProvidersAcceptanceFindsAWithdrawnReservation() {
        Reservation reservation = requestedByAisyah();
        reservation.withdraw(MONDAY_22_00);

        assertThatThrownBy(() -> reservation.accept(MONDAY_22_00.plusSeconds(2)))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("Only a Requested reservation can be accepted. This one is Withdrawn");

        assertThat(reservation.status()).isEqualTo(ReservationStatus.WITHDRAWN);
    }

    @Test
    @Tag("CHANGE-3")
    void endedReservationsAreFinal() {
        for (java.util.function.Consumer<Reservation> ending : List.<java.util.function.Consumer<Reservation>>of(
                r -> r.decline(MONDAY_22_00),
                r -> r.withdraw(MONDAY_22_00),
                r -> r.expire(TUESDAY_20_00),
                r -> {
                    r.accept(MONDAY_22_00);
                    r.cancelByProvider(MONDAY_22_00.plusSeconds(60));
                })) {
            Reservation reservation = requestedByAisyah();
            ending.accept(reservation);
            ReservationStatus ended = reservation.status();

            assertThatThrownBy(() -> reservation.accept(MONDAY_22_00)).isInstanceOf(ReservationRuleViolation.class);
            assertThatThrownBy(() -> reservation.decline(MONDAY_22_00)).isInstanceOf(ReservationRuleViolation.class);
            assertThatThrownBy(() -> reservation.withdraw(MONDAY_22_00)).isInstanceOf(ReservationRuleViolation.class);
            assertThatThrownBy(() -> reservation.expire(TUESDAY_20_00.plusSeconds(1)))
                    .isInstanceOf(ReservationRuleViolation.class);
            assertThatThrownBy(() -> reservation.cancelByCustomer(MONDAY_22_00)).isInstanceOf(ReservationRuleViolation.class);
            assertThatThrownBy(() -> reservation.cancelByProvider(MONDAY_22_00)).isInstanceOf(ReservationRuleViolation.class);
            assertThat(reservation.status()).isEqualTo(ended);
            assertThat(ended.ended()).isTrue();
        }
    }

    @Test
    @Tag("CHANGE-3")
    void aCompletedReservationRefusesCancellationByEitherParty() {
        Reservation reservation = requestedByAisyah();
        reservation.accept(MONDAY_22_00);
        reservation.complete(Scenes.saturdayAt(14, 0), List.of("after/kitchen.jpg"));

        assertThatThrownBy(() -> reservation.cancelByCustomer(Scenes.saturdayAt(15, 0)))
                .isInstanceOf(ReservationRuleViolation.class);
        assertThatThrownBy(() -> reservation.cancelByProvider(Scenes.saturdayAt(15, 0)))
                .isInstanceOf(ReservationRuleViolation.class);
        assertThat(reservation.status()).isEqualTo(ReservationStatus.COMPLETED);
    }

    @Test
    @Tag("CHANGE-3")
    void aRequestedOrReservedReservationIsNotEnded() {
        assertThat(ReservationStatus.REQUESTED.ended()).isFalse();
        assertThat(ReservationStatus.RESERVED.ended()).isFalse();
        assertThat(ReservationStatus.REQUESTED.label()).isEqualTo("Requested");
        assertThat(ReservationStatus.EXPIRED.label()).isEqualTo("Expired");
    }

    // Cannot be edited

    @Test
    @Tag("CHANGE-1")
    void whatWasBookedStaysTheSameWhateverHappensToTheReservation() {
        Checkout checkout = Scenes.aisyahsCheckout();
        Reservation reservation = Reservation.request(checkout, KEMAS_HOME, MONDAY_20_00);

        reservation.accept(MONDAY_22_00);

        assertThat(reservation.checkout()).isSameAs(checkout);
        assertThat(reservation.checkout().job()).isEqualTo(Scenes.saturday(10, 14));
        assertThat(reservation.checkout().terms().helpers()).isEqualTo(2);
        assertThat(reservation.total()).isEqualTo(Money.ofRinggit(220));
    }

    @Test
    @Tag("CHANGE-1")
    void reservationTermsCannotBeChanged() {
        List<String> changes = Arrays.stream(Reservation.class.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .filter(method -> !Modifier.isStatic(method.getModifiers()))
                .filter(method -> method.getParameterCount() > 0)
                .filter(method -> method.getReturnType() != boolean.class)
                .filter(method -> !method.getName().equals("quoteCancellation"))
                .map(Method::getName)
                .sorted()
                .toList();

        assertThat(changes)
                .containsExactly(
                        "accept",
                        "cancelByCustomer",
                        "cancelByProvider",
                        "complete",
                        "completionReminderSent",
                        "confirmCustomerNoShow",
                        "confirmProviderNoShow",
                        "decline",
                        "expire",
                        "stopForSuspension",
                        "withdraw");
    }

    // A paid checkout that cannot become a reservation

    @Test
    @Tag("RES-12")
    void aProviderThatCannotBeReservedAnyMoreRefusesAPaidCheckout() {
        Checkout checkout = Scenes.aisyahsCheckout();
        ProviderTerms suspended = ProviderTermsBuilder.kemasHome().notReservable().build();

        assertThatThrownBy(() -> Reservation.request(checkout, suspended, MONDAY_20_00))
                .isInstanceOfSatisfying(CannotReserve.class, e -> {
                    assertThat(e.reason()).isEqualTo(RejectionReason.NOT_RESERVABLE);
                    assertThat(e.getMessage()).isEqualTo("This provider cannot be reserved right now");
                });
    }

    @Test
    @Tag("RES-5")
    void aPaymentConfirmedWithLessNoticeThanTheProviderAskedForDoesNotMakeAReservation() {
        Checkout checkout = Scenes.aisyahsCheckout();
        Instant tooLate = Scenes.saturdayAt(8, 0).plusSeconds(1);

        assertThatThrownBy(() -> Reservation.request(checkout, KEMAS_HOME, tooLate))
                .isInstanceOfSatisfying(CannotReserve.class, e -> {
                    assertThat(e.reason()).isEqualTo(RejectionReason.NOT_RESERVABLE);
                    assertThat(e.getMessage()).isEqualTo("There is too little time left before the job to reserve it");
                });
        assertThat(Reservation.request(checkout, KEMAS_HOME, Scenes.saturdayAt(8, 0)).status())
                .isEqualTo(ReservationStatus.REQUESTED);
    }

    @Test
    @Tag("RES-9")
    void aReservationKeepsItsTermsEvenWhenTheProviderHasRaisedItsRateByTheTimeTheCustomerPays() {
        Checkout checkout = Scenes.aisyahsCheckout();
        ProviderTerms raised = ProviderTermsBuilder.kemasHome().rate(Money.ofRinggit(30)).build();

        Reservation reservation = Reservation.request(checkout, raised, MONDAY_20_00);

        assertThat(reservation.total()).isEqualTo(Money.ofRinggit(220));
        assertThat(reservation.checkout().terms().hourlyRate()).isEqualTo(Money.ofRinggit(25));
    }

    @Test
    @Tag("RES-14")
    void theAcceptancePolicyAtCheckoutDecidesNotTheOneNow() {
        ProviderTerms nowInstant = ProviderTermsBuilder.kemasHome().instant().build();

        Reservation reservation = Reservation.request(Scenes.aisyahsCheckout(), nowInstant, MONDAY_20_00);

        assertThat(reservation.status()).isEqualTo(ReservationStatus.REQUESTED);
    }

    @Test
    void aReservationRestoredFromStorageIsTheSameReservation() {
        Reservation reservation = requestedByAisyah();

        Reservation restored = Reservation.restore(
                reservation.checkout(),
                reservation.status(),
                reservation.requestedAt(),
                reservation.acceptanceDeadline().orElse(null),
                reservation.endedAt().orElse(null),
                reservation.endCause().orElse(null),
                reservation.afterPhotos(),
                reservation.remindersSent(),
                7);

        assertThat(restored).usingRecursiveComparison().ignoringFields("version").isEqualTo(reservation);
        assertThat(restored.version()).isEqualTo(7);
    }
}
