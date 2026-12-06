package com.homa.provider.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.ProviderCalendarSyncedIE;
import com.homa.ie.events.ProviderTermsChangedIE;
import com.homa.kernel.TimeInterval;
import com.homa.provider.domain.ExternalCalendar;
import com.homa.provider.usecase.dto.CalendarSettingRequest;
import com.homa.provider.usecase.dto.ExternalCalendarSyncRequest;
import com.homa.provider.usecase.exception.NoExternalCalendar;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class CalendarUseCasesTest {

    private static final TimeInterval TUESDAY_APPOINTMENT =
            new TimeInterval(Instant.parse("2026-12-08T06:00:00Z"), Instant.parse("2026-12-08T08:00:00Z"));

    private final ProviderWorld world = new ProviderWorld();

    private SetCalendar calendarSetter() {
        return new SetCalendar(world.providerRepository, world.calendarRepository, world.terms);
    }

    private SyncExternalCalendar sync() {
        return new SyncExternalCalendar(
                world.providerRepository, world.calendarRepository, world.calendarReader, world.notifier, world.publisher, world.clock);
    }

    private static List<CalendarSettingRequest.WorkingDay> mondayToSaturday() {
        return List.of(DayOfWeek.values()).stream()
                .filter(day -> day != DayOfWeek.SUNDAY)
                .map(day -> new CalendarSettingRequest.WorkingDay(day.name(), "08:00", "18:00"))
                .toList();
    }

    @Test
    @Tag("CAL-1")
    @Tag("CAL-2")
    void workingHoursAndBufferPublishProviderTermsChanged() {
        world.kemasHome();
        world.withSitiAndNurul();
        world.withOffering(1);

        var response = calendarSetter().set(new CalendarSettingRequest("kemas-home", mondayToSaturday(), 45L, null, null));

        assertThat(response.bufferMinutes()).isEqualTo(45);
        ProviderTermsChangedIE terms = world.onlyPublished(ProviderTermsChangedIE.class);
        assertThat(terms.bufferMinutes()).isEqualTo(45);
        assertThat(terms.workingHours()).hasSize(6).first().satisfies(day -> {
            assertThat(day.dayOfWeek()).isEqualTo("MONDAY");
            assertThat(day.start()).isEqualTo("08:00");
            assertThat(day.end()).isEqualTo("18:00");
        });
        assertThat(terms.workingHours()).extracting(ProviderTermsChangedIE.WorkingDay::dayOfWeek)
                .containsExactly("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY");
    }

    @Test
    @Tag("CAL-2")
    void settingOnlyTheHoursKeepsTheBufferAndSettingOnlyTheBufferKeepsTheHours() {
        world.kemasHome();
        calendarSetter().set(new CalendarSettingRequest("kemas-home", mondayToSaturday(), null, null, null));
        assertThat(world.calendars.get("kemas-home").buffer()).isEqualTo(Duration.ofMinutes(30));

        calendarSetter().set(new CalendarSettingRequest("kemas-home", null, 15L, null, null));

        assertThat(world.calendars.get("kemas-home").buffer()).isEqualTo(Duration.ofMinutes(15));
        assertThat(world.calendars.get("kemas-home").workingHours()).hasSize(6);
    }

    @Test
    @Tag("CAL-1")
    void theProviderChoosesWhichExternalCalendarToSync() {
        world.kemasHome();

        calendarSetter().set(new CalendarSettingRequest("kemas-home", null, null, "ICAL", "https://calendar.example.test/azman.ics"));

        assertThat(world.calendars.get("kemas-home").external())
                .isEqualTo(new ExternalCalendar(ExternalCalendar.Kind.ICAL, "https://calendar.example.test/azman.ics"));
    }

    @Test
    @Tag("CAL-1")
    void syncsGoogleCalendarAndICalLinksAndPublishesCalendarSynced() {
        world.kemasHome();
        for (ExternalCalendar source : List.of(
                new ExternalCalendar(ExternalCalendar.Kind.GOOGLE, "azman@example.test"),
                new ExternalCalendar(ExternalCalendar.Kind.ICAL, "https://calendar.example.test/azman.ics"))) {
            world.calendars.put("kemas-home", com.homa.provider.domain.Calendar.initial().syncingWith(source));
            world.externalBusy = List.of(TUESDAY_APPOINTMENT);
            world.events.clear();

            var response = sync().sync(new ExternalCalendarSyncRequest("kemas-home"));

            assertThat(response.synced()).isTrue();
            assertThat(world.calendars.get("kemas-home").busyBlocks()).containsExactly(TUESDAY_APPOINTMENT);
            assertThat(world.calendars.get("kemas-home").lastSyncedAt()).isEqualTo(ProviderWorld.NOW);
            ProviderCalendarSyncedIE event = world.onlyPublished(ProviderCalendarSyncedIE.class);
            assertThat(event.providerId()).isEqualTo("kemas-home");
            assertThat(event.busyBlocks()).containsExactly(TUESDAY_APPOINTMENT);
        }
        assertThat(world.notifications).isEmpty();
    }

    @Test
    @Tag("CAL-4")
    void failedSyncNotifiesProvider() {
        world.kemasHome();
        world.calendars.put(
                "kemas-home",
                com.homa.provider.domain.Calendar.initial()
                        .syncingWith(new ExternalCalendar(ExternalCalendar.Kind.GOOGLE, "azman@example.test"))
                        .synced(List.of(TUESDAY_APPOINTMENT), Instant.parse("2026-12-05T01:00:00Z")));
        world.externalCalendarDown = true;

        var response = sync().sync(new ExternalCalendarSyncRequest("kemas-home"));

        assertThat(response.synced()).isFalse();
        assertThat(world.notifications).containsExactly("calendar sync failed: kemas-home");
        assertThat(world.calendars.get("kemas-home").busyBlocks()).containsExactly(TUESDAY_APPOINTMENT);
        assertThat(world.calendars.get("kemas-home").lastSyncFailed()).isTrue();
        assertThat(world.events).isEmpty();
    }

    @Test
    @Tag("CAL-1")
    void aProviderWithNoExternalCalendarHasNothingToSync() {
        world.kemasHome();

        assertThatThrownBy(() -> sync().sync(new ExternalCalendarSyncRequest("kemas-home"))).isInstanceOf(NoExternalCalendar.class);
    }
}
