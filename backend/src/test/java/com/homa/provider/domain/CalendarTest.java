package com.homa.provider.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.TimeInterval;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class CalendarTest {

    private static final DailyHours EIGHT_TO_SIX = new DailyHours(LocalTime.of(8, 0), LocalTime.of(18, 0));
    private static final Instant SYNCED_AT = Instant.parse("2026-12-07T01:00:00Z");
    private static final TimeInterval TUESDAY_APPOINTMENT =
            new TimeInterval(Instant.parse("2026-12-08T06:00:00Z"), Instant.parse("2026-12-08T08:00:00Z"));

    private static Map<DayOfWeek, DailyHours> mondayToSaturday() {
        Map<DayOfWeek, DailyHours> hours = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek day : DayOfWeek.values()) {
            if (day != DayOfWeek.SUNDAY) {
                hours.put(day, EIGHT_TO_SIX);
            }
        }
        return hours;
    }

    @Test
    @Tag("CAL-1")
    void workingDaysAndHoursAndSyncedEventsSetAvailability() {
        // Kemas Home works Monday-Saturday 8:00-18:00. A synced Tuesday 14:00-16:00 appointment blocks that time.
        Calendar calendar = Calendar.initial()
                .withWorkingHours(mondayToSaturday())
                .synced(List.of(TUESDAY_APPOINTMENT), SYNCED_AT);

        assertThat(calendar.workingHours()).containsEntry(DayOfWeek.MONDAY, EIGHT_TO_SIX).containsEntry(DayOfWeek.SATURDAY, EIGHT_TO_SIX);
        assertThat(calendar.workingHours()).doesNotContainKey(DayOfWeek.SUNDAY);
        assertThat(calendar.busyBlocks()).containsExactly(TUESDAY_APPOINTMENT);
        assertThat(calendar.lastSyncedAt()).isEqualTo(SYNCED_AT);
    }

    @Test
    @Tag("CAL-1")
    void aNewProviderWorksOnNoDayAndHasSyncedNothing() {
        Calendar calendar = Calendar.initial();

        assertThat(calendar.workingHours()).isEmpty();
        assertThat(calendar.busyBlocks()).isEmpty();
        assertThat(calendar.external()).isNull();
        assertThat(calendar.lastSyncedAt()).isNull();
        assertThat(calendar.lastSyncFailed()).isFalse();
    }

    @Test
    @Tag("CAL-1")
    void syncsGoogleCalendarOrAnyCalendarWithAnICalLink() {
        ExternalCalendar google = new ExternalCalendar(ExternalCalendar.Kind.GOOGLE, "azman@example.test");
        ExternalCalendar ical = new ExternalCalendar(ExternalCalendar.Kind.ICAL, "https://calendar.example.test/azman.ics");

        assertThat(Calendar.initial().syncingWith(google).external()).isEqualTo(google);
        assertThat(Calendar.initial().syncingWith(google).syncingWith(ical).external()).isEqualTo(ical);
    }

    @Test
    @Tag("CAL-1")
    void aSyncReplacesWhatWasSyncedBefore() {
        TimeInterval later = new TimeInterval(Instant.parse("2026-12-09T06:00:00Z"), Instant.parse("2026-12-09T07:00:00Z"));
        Calendar calendar = Calendar.initial().synced(List.of(TUESDAY_APPOINTMENT), SYNCED_AT).synced(List.of(later), SYNCED_AT.plusSeconds(60));

        assertThat(calendar.busyBlocks()).containsExactly(later);
        assertThat(calendar.lastSyncedAt()).isEqualTo(SYNCED_AT.plusSeconds(60));
    }

    @Test
    @Tag("CAL-1")
    void workingHoursKeepTheirStartAndEnd() {
        DailyHours hours = new DailyHours(LocalTime.of(8, 0), LocalTime.of(8, 1));

        assertThat(hours.start()).isEqualTo(LocalTime.of(8, 0));
        assertThat(hours.end()).isEqualTo(LocalTime.of(8, 1));
    }

    @Test
    @Tag("CAL-1")
    void workingHoursMustEndAfterTheyStart() {
        assertThatThrownBy(() -> new DailyHours(LocalTime.of(18, 0), LocalTime.of(8, 0))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DailyHours(LocalTime.of(8, 0), LocalTime.of(8, 0))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @Tag("CAL-2")
    void bufferDefaultsToThirtyMinutes() {
        assertThat(Calendar.initial().buffer()).isEqualTo(Duration.ofMinutes(30));
    }

    @Test
    @Tag("CAL-2")
    void aProviderSetsItsBuffer() {
        assertThat(Calendar.initial().withBuffer(Duration.ofMinutes(45)).buffer()).isEqualTo(Duration.ofMinutes(45));
        assertThat(Calendar.initial().withBuffer(Duration.ZERO).buffer()).isEqualTo(Duration.ZERO);
        assertThatThrownBy(() -> Calendar.initial().withBuffer(Duration.ofMinutes(-1))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @Tag("CAL-4")
    void failedSyncKeepsLastSyncedCalendar() {
        Calendar synced = Calendar.initial().synced(List.of(TUESDAY_APPOINTMENT), SYNCED_AT);

        Calendar failed = synced.syncFailed();

        assertThat(failed.busyBlocks()).containsExactly(TUESDAY_APPOINTMENT);
        assertThat(failed.lastSyncedAt()).isEqualTo(SYNCED_AT);
        assertThat(failed.lastSyncFailed()).isTrue();
    }

    @Test
    @Tag("CAL-4")
    void aLaterSuccessfulSyncClearsTheFailure() {
        Calendar recovered = Calendar.initial().syncFailed().synced(List.of(), SYNCED_AT);

        assertThat(recovered.lastSyncFailed()).isFalse();
    }

    @Test
    @Tag("CAL-1")
    void changingOneInputKeepsTheOthers() {
        ExternalCalendar google = new ExternalCalendar(ExternalCalendar.Kind.GOOGLE, "azman@example.test");
        Calendar calendar = Calendar.initial()
                .withWorkingHours(mondayToSaturday())
                .withBuffer(Duration.ofMinutes(15))
                .syncingWith(google)
                .synced(List.of(TUESDAY_APPOINTMENT), SYNCED_AT);

        Calendar changed = calendar.withBuffer(Duration.ofMinutes(20));
        assertThat(changed.workingHours()).isEqualTo(calendar.workingHours());
        assertThat(changed.external()).isEqualTo(google);
        assertThat(changed.busyBlocks()).containsExactly(TUESDAY_APPOINTMENT);

        Calendar rehoused = calendar.withWorkingHours(Map.of());
        assertThat(rehoused.buffer()).isEqualTo(Duration.ofMinutes(15));
        assertThat(rehoused.external()).isEqualTo(google);
        assertThat(rehoused.busyBlocks()).containsExactly(TUESDAY_APPOINTMENT);

        Calendar relinked = calendar.syncingWith(new ExternalCalendar(ExternalCalendar.Kind.ICAL, "x"));
        assertThat(relinked.workingHours()).isEqualTo(calendar.workingHours());
        assertThat(relinked.buffer()).isEqualTo(Duration.ofMinutes(15));
        assertThat(relinked.busyBlocks()).containsExactly(TUESDAY_APPOINTMENT);

        Calendar failed = calendar.syncFailed();
        assertThat(failed.workingHours()).isEqualTo(calendar.workingHours());
        assertThat(failed.buffer()).isEqualTo(Duration.ofMinutes(15));
        assertThat(failed.external()).isEqualTo(google);

        Calendar resynced = calendar.synced(List.of(), SYNCED_AT);
        assertThat(resynced.workingHours()).isEqualTo(calendar.workingHours());
        assertThat(resynced.buffer()).isEqualTo(Duration.ofMinutes(15));
        assertThat(resynced.external()).isEqualTo(google);
    }
}
