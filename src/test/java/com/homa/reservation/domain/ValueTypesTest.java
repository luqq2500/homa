package com.homa.reservation.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import com.homa.kernel.Money;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ValueTypesTest {

    @Test
    void anIdCannotBeBlankAndEachNewReservationGetsItsOwn() {
        assertThatIllegalArgumentException().isThrownBy(() -> new ReservationId(" ")).withMessage("The reservation ID is required");
        assertThatIllegalArgumentException().isThrownBy(() -> new ProviderId("")).withMessage("The provider ID is required");
        assertThatIllegalArgumentException().isThrownBy(() -> new HomeownerId(null)).withMessage("The homeowner ID is required");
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
        assertThat(HomaValues.current()).isEqualTo(new HomaValues(Duration.ofHours(24), Duration.ofHours(1)));
        assertThatIllegalArgumentException().isThrownBy(() -> new HomaValues(Duration.ZERO, Duration.ofHours(1)))
                .withMessage("The acceptance window must be longer than zero");
        assertThatIllegalArgumentException().isThrownBy(() -> new HomaValues(Duration.ofHours(-1), Duration.ofHours(1)));
        assertThatIllegalArgumentException().isThrownBy(() -> new HomaValues(Duration.ofHours(24), Duration.ofHours(-1)))
                .withMessage("The acceptance lead cannot be negative");
        assertThat(new HomaValues(Duration.ofHours(24), Duration.ZERO).acceptanceLead()).isZero();
        assertThatNullPointerException().isThrownBy(() -> new HomaValues(null, Duration.ZERO)).withMessage("acceptanceWindow");
        assertThatNullPointerException().isThrownBy(() -> new HomaValues(Duration.ofHours(1), null)).withMessage("acceptanceLead");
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
    void aHomeownersProfileNeedsWhoTheyAreWhereTheyLiveAndWhenItWasAnnounced() {
        HomeAddress address = new HomeAddress("12 Jalan Salak 3", "Salak Tinggi", "Guardhouse");
        HomeownerId id = new HomeownerId("aisyah-1");
        Instant at = Instant.parse("2026-12-07T12:00:00Z");

        assertThatIllegalArgumentException().isThrownBy(() -> new HomeownerProfile(id, " ", address, at))
                .withMessage("The Google or Apple account is required");
        assertThatNullPointerException().isThrownBy(() -> new HomeownerProfile(null, "GOOGLE:1", address, at))
                .withMessage("id");
        assertThatNullPointerException().isThrownBy(() -> new HomeownerProfile(id, "GOOGLE:1", null, at))
                .withMessage("address");
        assertThatNullPointerException().isThrownBy(() -> new HomeownerProfile(id, "GOOGLE:1", address, null))
                .withMessage("asOf");
    }

    @Test
    void aProvidersTermsNeedTheirOwnersAccountAndEveryTerm() {
        ProviderTerms kemasHome = ProviderTermsBuilder.kemasHome().build();

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ProviderTerms(
                        kemasHome.id(), "", true, kemasHome.jobs(), kemasHome.cities(), kemasHome.hourlyRate(),
                        kemasHome.travelFee(), kemasHome.acceptancePolicy(), kemasHome.minimumNotice(), kemasHome.buffer(),
                        1, kemasHome.minimumDuration(), 2, kemasHome.asOf()))
                .withMessage("The owner's Google or Apple account is required");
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
