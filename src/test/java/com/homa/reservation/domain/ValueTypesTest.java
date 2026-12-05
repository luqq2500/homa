package com.homa.reservation.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.Money;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ValueTypesTest {

    @Test
    void anIdCannotBeBlankAndEachNewReservationGetsItsOwn() {
        assertThatIllegalArgumentException().isThrownBy(() -> new ReservationId(" ")).withMessage("The reservation ID is required");
        assertThatIllegalArgumentException().isThrownBy(() -> new ProviderId("")).withMessage("The provider ID is required");
        assertThatIllegalArgumentException().isThrownBy(() -> new CustomerId(null)).withMessage("The customer ID is required");
        assertThat(ReservationId.generate()).isNotEqualTo(ReservationId.generate());
    }

    @Test
    @Tag("RES-3")
    void aHomeAddressNeedsTheAddressItsCityAndAnArrivalNote() {
        assertThatIllegalArgumentException().isThrownBy(() -> new HomeAddress(" ", "Salak Tinggi", "Guardhouse"))
                .withMessage("The home address is required");
        assertThatIllegalArgumentException().isThrownBy(() -> new HomeAddress("12 Jalan Salak 3", null, "Guardhouse"))
                .withMessage("The city is required");
        assertThatIllegalArgumentException().isThrownBy(() -> new HomeAddress("12 Jalan Salak 3", "Salak Tinggi", ""))
                .withMessage("The arrival note is required");
    }

    @Test
    void aWorkingDayEndsAfterItStarts() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new WorkingDay(DayOfWeek.MONDAY, LocalTime.of(18, 0), LocalTime.of(8, 0)))
                .withMessage("A working day must end after it starts");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new WorkingDay(DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(8, 0)));
        assertThatNullPointerException().isThrownBy(() -> new WorkingDay(null, LocalTime.of(8, 0), LocalTime.of(9, 0)))
                .withMessage("day");
        assertThatNullPointerException().isThrownBy(() -> new WorkingDay(DayOfWeek.MONDAY, null, LocalTime.of(9, 0)))
                .withMessage("from");
        assertThatNullPointerException().isThrownBy(() -> new WorkingDay(DayOfWeek.MONDAY, LocalTime.of(8, 0), null))
                .withMessage("to");
    }

    @Test
    @Tag("RES-16")
    void homasValuesAreADayToAcceptAndAnHourBeforeTheJob() {
        HomaValues homa = HomaValues.current();

        assertThat(homa.acceptanceWindow()).isEqualTo(Duration.ofHours(24));
        assertThat(homa.acceptanceLead()).isEqualTo(Duration.ofHours(1));
        assertThatIllegalArgumentException().isThrownBy(() -> homaValues(Duration.ZERO, Duration.ofHours(1)))
                .withMessage("The acceptance window must be longer than zero");
        assertThatIllegalArgumentException().isThrownBy(() -> homaValues(Duration.ofHours(-1), Duration.ofHours(1)));
        assertThatIllegalArgumentException().isThrownBy(() -> homaValues(Duration.ofHours(24), Duration.ofHours(-1)))
                .withMessage("The acceptance lead cannot be negative");
        assertThat(homaValues(Duration.ofHours(24), Duration.ZERO).acceptanceLead()).isZero();
        assertThatNullPointerException().isThrownBy(() -> homaValues(null, Duration.ZERO)).withMessage("acceptanceWindow");
        assertThatNullPointerException().isThrownBy(() -> homaValues(Duration.ofHours(1), null)).withMessage("acceptanceLead");
    }

    @Test
    @Tag("REPORT-1")
    @Tag("PAID-2")
    void theProtectionWindowLastsADayPastTheJobEnd() {
        HomaValues homa = HomaValues.current();

        assertThat(homa.protectionWindowExtension()).isEqualTo(Duration.ofHours(24));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new HomaValues(Duration.ofHours(24), Duration.ofHours(1), Duration.ofHours(24), Duration.ZERO, List.of()))
                .withMessage("The Protection Window must last past the job end");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new HomaValues(Duration.ofHours(24), Duration.ofHours(1), Duration.ofHours(24), Duration.ofHours(-1), List.of()));
        assertThatNullPointerException()
                .isThrownBy(() -> new HomaValues(Duration.ofHours(24), Duration.ofHours(1), Duration.ofHours(24), null, List.of()))
                .withMessage("protectionWindowExtension");
    }

    @Test
    @Tag("CHANGE-4")
    void aCustomerCancelsForFreeUntilADayBeforeTheJobStarts() {
        assertThat(HomaValues.current().freeCancellationCutoff()).isEqualTo(Duration.ofHours(24));
        assertThat(cutOff(Duration.ZERO).freeCancellationCutoff()).isZero();
        assertThatIllegalArgumentException()
                .isThrownBy(() -> cutOff(Duration.ofMinutes(-1)))
                .withMessage("The free cancellation cut-off cannot be negative");
        assertThatNullPointerException().isThrownBy(() -> cutOff(null)).withMessage("freeCancellationCutoff");
    }

    @Test
    @Tag("CHANGE-5")
    void aCustomerWhoCancelsLateCanNotPayMoreThanTheTotal() {
        Money total = Money.ofRinggit(220);

        MoneyOutcome everything = MoneyOutcome.customerPays(total, total);

        assertThat(everything.customerRefund()).isEqualTo(Money.ofSen(0));
        assertThat(everything.providerEarning()).isEqualTo(total);
        assertThatThrownBy(() -> MoneyOutcome.customerPays(total, total.plus(Money.ofSen(1))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @Tag("HANDLE-4")
    void providersAreRemindedAtTheJobEndAndTwoHoursLater() {
        assertThat(HomaValues.current().completionReminders()).containsExactly(Duration.ZERO, Duration.ofHours(2));
    }

    @Test
    @Tag("HANDLE-4")
    void eachReminderComesAtTheJobEndOrLaterAndAfterTheOneBefore() {
        String message = "A reminder comes at the job end or later, and after the one before it";

        assertThatIllegalArgumentException().isThrownBy(() -> reminders(Duration.ofMinutes(-1))).withMessage(message);
        assertThatIllegalArgumentException().isThrownBy(() -> reminders(Duration.ZERO, Duration.ZERO)).withMessage(message);
        assertThatIllegalArgumentException()
                .isThrownBy(() -> reminders(Duration.ZERO, Duration.ofHours(2), Duration.ofHours(1)))
                .withMessage(message);
        assertThat(reminders(Duration.ZERO, Duration.ofNanos(1)).completionReminders())
                .containsExactly(Duration.ZERO, Duration.ofNanos(1));
        assertThat(reminders().completionReminders()).isEmpty();
        assertThatNullPointerException()
                .isThrownBy(() -> new HomaValues(Duration.ofHours(24), Duration.ofHours(1), Duration.ofHours(24), Duration.ofHours(24), null))
                .withMessage("completionReminders");
    }

    private static HomaValues cutOff(Duration cutOff) {
        return new HomaValues(Duration.ofHours(24), Duration.ofHours(1), cutOff, Duration.ofHours(24), List.of());
    }

    private static HomaValues homaValues(Duration window, Duration lead) {
        return new HomaValues(window, lead, Duration.ofHours(24), Duration.ofHours(24), List.of());
    }

    private static HomaValues reminders(Duration... reminders) {
        return new HomaValues(Duration.ofHours(24), Duration.ofHours(1), Duration.ofHours(24), Duration.ofHours(24), List.of(reminders));
    }

    @Test
    @Tag("RES-9")
    void reservationTermsNeedEveryTermAndAtLeastOneHelper() {
        Money rate = Money.ofRinggit(25);
        Money travel = Money.ofRinggit(20);
        Duration notice = Duration.ofHours(2);
        Duration buffer = Duration.ofMinutes(30);
        HomaValues homa = HomaValues.current();

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ReservationTerms(rate, 0, travel, AcceptancePolicy.REQUEST, notice, buffer, homa))
                .withMessage("A reservation has at least one helper");
        assertThatNullPointerException()
                .isThrownBy(() -> new ReservationTerms(null, 1, travel, AcceptancePolicy.REQUEST, notice, buffer, homa))
                .withMessage("hourlyRate");
        assertThatNullPointerException()
                .isThrownBy(() -> new ReservationTerms(rate, 1, null, AcceptancePolicy.REQUEST, notice, buffer, homa))
                .withMessage("travelFee");
        assertThatNullPointerException()
                .isThrownBy(() -> new ReservationTerms(rate, 1, travel, null, notice, buffer, homa))
                .withMessage("acceptancePolicy");
        assertThatNullPointerException()
                .isThrownBy(() -> new ReservationTerms(rate, 1, travel, AcceptancePolicy.REQUEST, null, buffer, homa))
                .withMessage("minimumNotice");
        assertThatNullPointerException()
                .isThrownBy(() -> new ReservationTerms(rate, 1, travel, AcceptancePolicy.REQUEST, notice, null, homa))
                .withMessage("buffer");
        assertThatNullPointerException()
                .isThrownBy(() -> new ReservationTerms(rate, 1, travel, AcceptancePolicy.REQUEST, notice, buffer, null))
                .withMessage("homa");
    }

    @Test
    @Tag("RES-7")
    void theHoursFeeIsRoundedOnceToTheSen() {
        ReservationTerms threeHelpers = new ReservationTerms(
                Money.ofSen(1001), 3, Money.ofSen(0), AcceptancePolicy.REQUEST, Duration.ofHours(2),
                Duration.ofMinutes(30), HomaValues.current());

        // 1001 sen x 3 helpers x 1h15 = 3753.75, which is rounded once to 3754.
        assertThat(threeHelpers.hoursFee(Duration.ofMinutes(75))).isEqualTo(Money.ofSen(3754));
        assertThat(threeHelpers.total(Duration.ofMinutes(75))).isEqualTo(Money.ofSen(3754));
    }

    @Test
    void aCustomersProfileNeedsWhoTheyAreWhereTheyLiveAndWhenItWasAnnounced() {
        HomeAddress address = new HomeAddress("12 Jalan Salak 3", "Salak Tinggi", "Guardhouse");
        CustomerId id = new CustomerId("aisyah-1");
        Instant at = Instant.parse("2026-12-07T12:00:00Z");

        assertThatIllegalArgumentException().isThrownBy(() -> new CustomerProfile(id, " ", address, at))
                .withMessage("The Google or Apple account is required");
        assertThatNullPointerException().isThrownBy(() -> new CustomerProfile(null, "GOOGLE:1", address, at))
                .withMessage("id");
        assertThatNullPointerException().isThrownBy(() -> new CustomerProfile(id, "GOOGLE:1", null, at))
                .withMessage("address");
        assertThatNullPointerException().isThrownBy(() -> new CustomerProfile(id, "GOOGLE:1", address, null))
                .withMessage("asOf");
    }

    @Test
    void aProvidersTermsNeedTheirProvidersAccountAndEveryTerm() {
        ProviderTerms kemasHome = ProviderTermsBuilder.kemasHome().build();

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ProviderTerms(
                        kemasHome.id(), "", true, kemasHome.jobs(), kemasHome.cities(), kemasHome.hourlyRate(),
                        kemasHome.travelFee(), kemasHome.acceptancePolicy(), kemasHome.minimumNotice(), kemasHome.buffer(),
                        1, kemasHome.minimumDuration(), 2, kemasHome.asOf()))
                .withMessage("The provider's Google or Apple account is required");
        assertThatNullPointerException()
                .isThrownBy(() -> new ProviderTerms(
                        null, "GOOGLE:1", true, Set.of(), Set.of(), kemasHome.hourlyRate(), kemasHome.travelFee(),
                        kemasHome.acceptancePolicy(), kemasHome.minimumNotice(), kemasHome.buffer(), 1,
                        kemasHome.minimumDuration(), 2, kemasHome.asOf()))
                .withMessage("id");
    }

    @Test
    @Tag("RES-3")
    void aDateAndATimeInMalaysiaAreEightHoursAheadOfUtc() {
        assertThat(MalaysiaTime.at(LocalDate.of(2026, 12, 12), LocalTime.of(10, 0)))
                .isEqualTo(Instant.parse("2026-12-12T02:00:00Z"));
    }

    @Test
    void whatAMoneyOutcomePaysOutAddsUpToTheTotal() {
        MoneyOutcome outcome = new MoneyOutcome(Money.ofRinggit(170), Money.ofRinggit(50));

        assertThat(outcome.total()).isEqualTo(Money.ofRinggit(220));
        assertThat(MoneyOutcome.fullRefund(Money.ofRinggit(220)).providerEarning()).isEqualTo(Money.ofSen(0));
    }
}
