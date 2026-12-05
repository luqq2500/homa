package com.homa.reservation.domain;

import static com.homa.reservation.domain.Scenes.saturday;
import static com.homa.reservation.domain.Scenes.saturdayAt;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.TimeInterval;
import com.homa.reservation.domain.exception.CannotReserve;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ProviderScheduleTest {

    private static final Duration BUFFER = Duration.ofMinutes(30);
    private static final Instant SOMETIME_AGO = Instant.parse("2026-12-01T00:00:00Z");

    private final ProviderSchedule kemasHome = ProviderSchedule.empty(ProviderTermsBuilder.KEMAS_HOME_ID);

    private ProviderSchedule kemasHomeWorkingMondayToSaturday() {
        kemasHome.updateWorkingHours(SOMETIME_AGO, ProviderTermsBuilder.MONDAY_TO_SATURDAY);
        return kemasHome;
    }

    private static TimeInterval onDay(LocalDate date, int fromHour, int fromMinute, int toHour, int toMinute) {
        return new TimeInterval(
                MalaysiaTime.at(date, LocalTime.of(fromHour, fromMinute)),
                MalaysiaTime.at(date, LocalTime.of(toHour, toMinute)));
    }

    private static CannotReserve slotTaken(Runnable action) {
        return (CannotReserve) catchThrowable(action);
    }

    private static Throwable catchThrowable(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            return e;
        }
        throw new AssertionError("Expected the time not to be free");
    }

    // Working hours

    @Test
    @Tag("RES-4")
    void aProviderThatHasAnnouncedNoWorkingHoursIsNeverFree() {
        assertThatThrownBy(() -> kemasHome.ensureFree(saturday(10, 14), BUFFER))
                .isInstanceOfSatisfying(CannotReserve.class, e -> {
                    assertThat(e.reason()).isEqualTo(RejectionReason.SLOT_TAKEN);
                    assertThat(e.getMessage()).isEqualTo("The provider does not work at that time");
                });
    }

    @Test
    @Tag("RES-4")
    void theProviderWorksMondayToSaturdayFromEightToSixSoSaturdayTenToTwoIsFree() {
        ProviderSchedule schedule = kemasHomeWorkingMondayToSaturday();

        assertThatCode(() -> schedule.ensureFree(saturday(10, 14), BUFFER)).doesNotThrowAnyException();
        assertThatCode(() -> schedule.ensureFree(saturday(8, 18), BUFFER)).doesNotThrowAnyException();
    }

    @Test
    @Tag("RES-4")
    void jobOutsideWorkingHoursIsRefused() {
        ProviderSchedule schedule = kemasHomeWorkingMondayToSaturday();

        assertThat(slotTaken(() -> schedule.ensureFree(onDay(Scenes.SATURDAY, 7, 45, 10, 0), BUFFER)).getMessage())
                .isEqualTo("The provider does not work at that time");
        assertThat(slotTaken(() -> schedule.ensureFree(onDay(Scenes.SATURDAY, 16, 0, 18, 15), BUFFER)).getMessage())
                .isEqualTo("The provider does not work at that time");
        assertThat(slotTaken(() -> schedule.ensureFree(onDay(Scenes.SATURDAY, 17, 0, 19, 0), BUFFER)).getMessage())
                .isEqualTo("The provider does not work at that time");
    }

    @Test
    @Tag("RES-4")
    void aJobCannotBeOnADayTheProviderDoesNotWork() {
        ProviderSchedule schedule = kemasHomeWorkingMondayToSaturday();
        LocalDate sunday = Scenes.SATURDAY.plusDays(1);

        assertThat(slotTaken(() -> schedule.ensureFree(onDay(sunday, 10, 0, 12, 0), BUFFER)).reason())
                .isEqualTo(RejectionReason.SLOT_TAKEN);
    }

    @Test
    @Tag("RES-4")
    void aJobThatRunsPastMidnightIsNotWithinAnyWorkingDay() {
        ProviderSchedule schedule = ProviderSchedule.empty(ProviderTermsBuilder.KEMAS_HOME_ID);
        schedule.updateWorkingHours(SOMETIME_AGO, List.of(
                new WorkingDay(DayOfWeek.SATURDAY, LocalTime.of(0, 0), LocalTime.of(23, 59)),
                new WorkingDay(DayOfWeek.SUNDAY, LocalTime.of(0, 0), LocalTime.of(23, 59))));
        TimeInterval overMidnight = new TimeInterval(saturdayAt(23, 0), saturdayAt(23, 0).plus(Duration.ofHours(2)));

        assertThat(slotTaken(() -> schedule.ensureFree(overMidnight, BUFFER)).reason())
                .isEqualTo(RejectionReason.SLOT_TAKEN);
    }

    @Test
    @Tag("RES-4")
    void workingHoursAreReadInMalaysiaTime() {
        ProviderSchedule schedule = kemasHomeWorkingMondayToSaturday();
        // 10:00 in Malaysia is 02:00 UTC. Read as UTC it would be before 08:00.
        assertThatCode(() -> schedule.ensureFree(saturday(10, 12), BUFFER)).doesNotThrowAnyException();
    }

    @Test
    @Tag("RES-4")
    void aProviderTakesTheWorkingHoursOfTheLatestAnnouncementAndIgnoresAnOlderOne() {
        ProviderSchedule schedule = kemasHomeWorkingMondayToSaturday();
        Instant later = SOMETIME_AGO.plusSeconds(60);
        schedule.updateWorkingHours(later, List.of(new WorkingDay(DayOfWeek.SATURDAY, LocalTime.of(8, 0), LocalTime.of(12, 0))));

        schedule.updateWorkingHours(SOMETIME_AGO.plusSeconds(30), ProviderTermsBuilder.MONDAY_TO_SATURDAY);

        assertThat(schedule.workingHours()).hasSize(1);
        assertThat(schedule.workingHoursAsOf()).isEqualTo(later);
        assertThat(slotTaken(() -> schedule.ensureFree(saturday(14, 16), BUFFER)).reason())
                .isEqualTo(RejectionReason.SLOT_TAKEN);
    }

    @Test
    @Tag("RES-4")
    void anAnnouncementMadeAtTheSameMomentReplacesTheOneInUse() {
        ProviderSchedule schedule = kemasHomeWorkingMondayToSaturday();
        List<WorkingDay> saturdayMorning = List.of(new WorkingDay(DayOfWeek.SATURDAY, LocalTime.of(8, 0), LocalTime.of(12, 0)));

        schedule.updateWorkingHours(SOMETIME_AGO, saturdayMorning);

        assertThat(schedule.workingHours()).isEqualTo(saturdayMorning);
    }

    // Busy time from synced calendars

    @Test
    @Tag("RES-4")
    @Tag("OFFER-4")
    void syncedBusyBlockMakesThatTimeUnavailable() {
        ProviderSchedule schedule = kemasHomeWorkingMondayToSaturday();
        schedule.updateBusy(SOMETIME_AGO, List.of(saturday(14, 16)));

        assertThat(slotTaken(() -> schedule.ensureFree(saturday(13, 15), BUFFER)).getMessage())
                .isEqualTo("The provider is busy at that time");
        assertThat(slotTaken(() -> schedule.ensureFree(saturday(15, 17), BUFFER)).getMessage())
                .isEqualTo("The provider is busy at that time");
        assertThat(slotTaken(() -> schedule.ensureFree(saturday(14, 16), BUFFER)).getMessage())
                .isEqualTo("The provider is busy at that time");
    }

    @Test
    @Tag("RES-4")
    void aJobThatEndsWhenAnAppointmentStartsOrStartsWhenItEndsIsFree() {
        ProviderSchedule schedule = kemasHomeWorkingMondayToSaturday();
        schedule.updateBusy(SOMETIME_AGO, List.of(saturday(14, 16)));

        assertThatCode(() -> schedule.ensureFree(saturday(10, 14), Duration.ZERO)).doesNotThrowAnyException();
        assertThatCode(() -> schedule.ensureFree(saturday(16, 18), BUFFER)).doesNotThrowAnyException();
    }

    @Test
    @Tag("RES-4")
    void theLatestSyncReplacesTheBusyTimeAndAnOlderSyncIsIgnored() {
        ProviderSchedule schedule = kemasHomeWorkingMondayToSaturday();
        Instant sync = SOMETIME_AGO.plusSeconds(60);
        schedule.updateBusy(sync, List.of(saturday(14, 16)));
        schedule.updateBusy(SOMETIME_AGO.plusSeconds(30), List.of(saturday(8, 10)));

        assertThat(schedule.busy()).containsExactly(saturday(14, 16));
        assertThat(schedule.busyAsOf()).isEqualTo(sync);

        schedule.updateBusy(sync, List.of());

        assertThat(schedule.busy()).isEmpty();
        assertThatCode(() -> schedule.ensureFree(saturday(14, 16), BUFFER)).doesNotThrowAnyException();
    }

    // One reservation at a time

    @Test
    @Tag("RES-10")
    void requestedOrReservedReservationBlocksJobPlusBuffer() {
        ProviderSchedule schedule = kemasHomeWorkingMondayToSaturday();

        schedule.claim(ReservationId.generate(), saturday(10, 14), BUFFER);

        assertThat(schedule.held().values()).containsExactly(new TimeInterval(saturdayAt(10, 0), saturdayAt(14, 30)));
        assertThat(slotTaken(() -> schedule.ensureFree(onDay(Scenes.SATURDAY, 14, 15, 16, 0), BUFFER)).getMessage())
                .isEqualTo("The provider already has a reservation at that time");
        assertThatCode(() -> schedule.ensureFree(onDay(Scenes.SATURDAY, 14, 30, 16, 0), BUFFER)).doesNotThrowAnyException();
    }

    @Test
    @Tag("RES-4")
    @Tag("RES-10")
    void earliestStartAfterAnotherJobIsTenThirty() {
        ProviderSchedule schedule = kemasHomeWorkingMondayToSaturday();
        schedule.claim(ReservationId.generate(), saturday(8, 10), BUFFER);

        assertThat(slotTaken(() -> schedule.ensureFree(onDay(Scenes.SATURDAY, 10, 15, 12, 0), BUFFER)).reason())
                .isEqualTo(RejectionReason.SLOT_TAKEN);
        assertThatCode(() -> schedule.ensureFree(onDay(Scenes.SATURDAY, 10, 30, 12, 0), BUFFER)).doesNotThrowAnyException();
    }

    @Test
    @Tag("RES-10")
    void aJobThatWouldLeaveTooLittleBufferBeforeTheNextReservationIsRefusedToo() {
        ProviderSchedule schedule = kemasHomeWorkingMondayToSaturday();
        schedule.claim(ReservationId.generate(), saturday(14, 16), BUFFER);

        assertThat(slotTaken(() -> schedule.ensureFree(onDay(Scenes.SATURDAY, 12, 0, 13, 45), BUFFER)).reason())
                .isEqualTo(RejectionReason.SLOT_TAKEN);
        assertThatCode(() -> schedule.ensureFree(onDay(Scenes.SATURDAY, 12, 0, 13, 30), BUFFER)).doesNotThrowAnyException();
    }

    @Test
    @Tag("RES-10")
    void declineOrExpiryFreesTheProvidersTime() {
        ProviderSchedule schedule = kemasHomeWorkingMondayToSaturday();
        ReservationId aisyahs = ReservationId.generate();
        schedule.claim(aisyahs, saturday(10, 14), BUFFER);

        schedule.release(aisyahs);

        assertThat(schedule.held()).isEmpty();
        assertThatCode(() -> schedule.ensureFree(saturday(10, 14), BUFFER)).doesNotThrowAnyException();
    }

    @Test
    @Tag("RES-10")
    void releasingAReservationThatHoldsNothingChangesNothing() {
        ProviderSchedule schedule = kemasHomeWorkingMondayToSaturday();
        ReservationId aisyahs = ReservationId.generate();
        schedule.claim(aisyahs, saturday(10, 14), BUFFER);

        schedule.release(ReservationId.generate());

        assertThat(schedule.held()).containsOnlyKeys(aisyahs);
    }

    @Test
    @Tag("RES-10")
    void aReservationOnAnotherDayDoesNotBlockSaturday() {
        ProviderSchedule schedule = kemasHomeWorkingMondayToSaturday();
        schedule.claim(ReservationId.generate(), onDay(Scenes.SATURDAY.minusDays(1), 10, 0, 14, 0), BUFFER);

        assertThatCode(() -> schedule.ensureFree(saturday(10, 14), BUFFER)).doesNotThrowAnyException();
    }

    // First confirmed payment wins

    @Test
    @Tag("RES-12")
    void theCustomersPaymentConfirmsFirstSoAnotherCustomerLosesTheSameTime() {
        ProviderSchedule schedule = kemasHomeWorkingMondayToSaturday();
        ReservationId aisyahs = ReservationId.generate();
        ReservationId meis = ReservationId.generate();

        schedule.claim(aisyahs, saturday(10, 14), BUFFER);

        assertThatThrownBy(() -> schedule.claim(meis, saturday(10, 14), BUFFER))
                .isInstanceOfSatisfying(CannotReserve.class, e -> assertThat(e.reason()).isEqualTo(RejectionReason.SLOT_TAKEN));
        assertThat(schedule.held()).containsOnlyKeys(aisyahs);
    }

    @Test
    @Tag("RES-12")
    void anotherCustomerLosesEvenWhenHerTimeOnlyOverlapsTheCustomersByAMinute() {
        ProviderSchedule schedule = kemasHomeWorkingMondayToSaturday();
        schedule.claim(ReservationId.generate(), saturday(10, 14), BUFFER);

        assertThat(slotTaken(() -> schedule.claim(ReservationId.generate(), onDay(Scenes.SATURDAY, 14, 29, 16, 0), BUFFER))
                        .reason())
                .isEqualTo(RejectionReason.SLOT_TAKEN);
    }

    @Test
    @Tag("RES-12")
    void claimingTheSameReservationTwiceHoldsItOnce() {
        ProviderSchedule schedule = kemasHomeWorkingMondayToSaturday();
        ReservationId aisyahs = ReservationId.generate();

        schedule.claim(aisyahs, saturday(10, 14), BUFFER);
        schedule.claim(aisyahs, saturday(10, 14), BUFFER);

        assertThat(schedule.held()).hasSize(1);
    }

    @Test
    @Tag("RES-12")
    void aClaimOutsideWorkingHoursOrOnBusyTimeFailsToo() {
        ProviderSchedule schedule = kemasHomeWorkingMondayToSaturday();
        schedule.updateBusy(SOMETIME_AGO, List.of(saturday(14, 16)));

        assertThat(slotTaken(() -> schedule.claim(ReservationId.generate(), saturday(15, 17), BUFFER)).reason())
                .isEqualTo(RejectionReason.SLOT_TAKEN);
        assertThat(slotTaken(() -> schedule.claim(ReservationId.generate(), onDay(Scenes.SATURDAY, 17, 0, 19, 0), BUFFER))
                        .reason())
                .isEqualTo(RejectionReason.SLOT_TAKEN);
        assertThat(schedule.held()).isEmpty();
    }

    @Test
    void aScheduleRestoredFromStorageHoldsWhatItHeld() {
        ProviderSchedule schedule = kemasHomeWorkingMondayToSaturday();
        ReservationId aisyahs = ReservationId.generate();
        schedule.claim(aisyahs, saturday(10, 14), BUFFER);
        schedule.updateBusy(SOMETIME_AGO, List.of(saturday(16, 17)));

        ProviderSchedule restored = ProviderSchedule.restore(
                schedule.providerId(), schedule.workingHours(), schedule.workingHoursAsOf(), schedule.busy(),
                schedule.busyAsOf(), Map.copyOf(schedule.held()), 3);

        assertThat(restored.version()).isEqualTo(3);
        assertThat(restored.providerId()).isEqualTo(ProviderTermsBuilder.KEMAS_HOME_ID);
        assertThat(restored.held()).isEqualTo(schedule.held());
        assertThat(slotTaken(() -> restored.ensureFree(saturday(10, 14), BUFFER)).reason())
                .isEqualTo(RejectionReason.SLOT_TAKEN);
    }

    @Test
    void aSchedulesHeldTimeCannotBeChangedFromOutside() {
        ProviderSchedule schedule = kemasHomeWorkingMondayToSaturday();

        assertThatThrownBy(() -> schedule.held().put(ReservationId.generate(), saturday(10, 14)))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
