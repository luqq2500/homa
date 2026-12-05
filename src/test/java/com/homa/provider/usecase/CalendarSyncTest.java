package com.homa.provider.usecase;

import static com.homa.provider.usecase.ProviderWorld.AZMAN;
import static com.homa.provider.usecase.ProviderWorld.GOOGLE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.ProviderCalendarSyncedIE;
import com.homa.ie.events.ProviderTermsChangedIE;
import com.homa.kernel.TimeInterval;
import com.homa.provider.domain.CalendarConnection;
import com.homa.provider.domain.CalendarSync;
import com.homa.provider.domain.PersonId;
import com.homa.provider.domain.Provider;
import com.homa.provider.domain.ProviderId;
import com.homa.provider.usecase.dto.ConnectCalendarRequest;
import com.homa.provider.usecase.dto.SetWorkingHoursRequest;
import com.homa.provider.usecase.exception.ProviderNotFound;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class CalendarSyncTest {

    private static final TimeInterval TUESDAY_AFTERNOON =
            new TimeInterval(Instant.parse("2026-12-08T06:00:00Z"), Instant.parse("2026-12-08T08:00:00Z"));
    private static final TimeInterval THURSDAY_MORNING =
            new TimeInterval(Instant.parse("2026-12-10T01:00:00Z"), Instant.parse("2026-12-10T03:00:00Z"));

    private final ProviderWorld world = new ProviderWorld();
    private ProviderId kemasHome;
    private PersonId azman;

    private void theProviderConnects(String code) {
        world.calendarConnector.connect(new ConnectCalendarRequest(GOOGLE, AZMAN, code));
    }

    private void theProviderIsLive() {
        kemasHome = world.kemasHomeGoesLive();
        azman = world.providers.findById(kemasHome).orElseThrow().personId();
    }

    private CalendarSync sync() {
        return world.calendars.findByProviderId(kemasHome).orElseThrow();
    }

    @Test
    @Tag("OFFER-4")
    void theProviderConnectsHisExternalCalendar() {
        theProviderIsLive();

        theProviderConnects("google-cal");

        assertThat(sync().connections()).containsExactly(new CalendarConnection("cal-google-cal"));
    }

    @Test
    @Tag("OFFER-4")
    void theProviderConnectsASecondCalendarAndKeepsTheFirst() {
        theProviderIsLive();
        theProviderConnects("google-cal");

        theProviderConnects("outlook-cal");

        assertThat(sync().connections())
                .containsExactly(new CalendarConnection("cal-google-cal"), new CalendarConnection("cal-outlook-cal"));
    }

    @Test
    @Tag("OFFER-4")
    @Tag("SETUP-3")
    void onlyAnProviderWithAProviderCanConnectACalendar() {
        assertThatThrownBy(() -> world.calendarConnector.connect(new ConnectCalendarRequest(GOOGLE, "nobody", "x")))
                .isInstanceOf(ProviderNotFound.class);
    }

    @Test
    @Tag("OFFER-4")
    void aSyncedTuesdayAppointmentBlocksThatTime() {
        theProviderIsLive();
        theProviderConnects("google-cal");
        world.calendarReader.busyIn("google-cal", TUESDAY_AFTERNOON);

        world.calendarSyncer.syncAll();

        assertThat(sync().busy()).containsExactly(TUESDAY_AFTERNOON);
        assertThat(sync().lastSyncedAt()).contains(world.clock.instant());
        ProviderCalendarSyncedIE event = world.events.last(ProviderCalendarSyncedIE.class);
        assertThat(event.providerId()).isEqualTo(kemasHome.value());
        assertThat(event.busy()).containsExactly(TUESDAY_AFTERNOON);
        assertThat(event.occurredAt()).isEqualTo(world.clock.instant());
        assertThat(event.eventId()).isNotBlank();
    }

    @Test
    @Tag("OFFER-4")
    void everyCalendarOfTheProviderIsReadForTheNextSixtyDays() {
        theProviderIsLive();
        theProviderConnects("google-cal");
        theProviderConnects("outlook-cal");
        world.calendarReader.busyIn("google-cal", TUESDAY_AFTERNOON);
        world.calendarReader.busyIn("outlook-cal", THURSDAY_MORNING);

        world.calendarSyncer.syncAll();

        assertThat(sync().busy()).containsExactlyInAnyOrder(TUESDAY_AFTERNOON, THURSDAY_MORNING);
        assertThat(world.calendarReader.windowsRead())
                .containsOnly(new TimeInterval(world.clock.instant(), world.clock.instant().plus(Duration.ofDays(60))))
                .hasSize(2);
    }

    @Test
    @Tag("OFFER-4")
    void aProviderWithNoCalendarIsNotSynced() {
        theProviderIsLive();

        world.calendarSyncer.syncAll();

        assertThat(world.calendarReader.windowsRead()).isEmpty();
        assertThat(world.events.of(ProviderCalendarSyncedIE.class)).isEmpty();
    }

    @Test
    @Tag("OFFER-4")
    void aSyncThatChangesNothingTellsNoOne() {
        theProviderIsLive();
        theProviderConnects("google-cal");
        world.calendarReader.busyIn("google-cal", TUESDAY_AFTERNOON);
        world.calendarSyncer.syncAll();

        world.clock.advance(Duration.ofMinutes(5));
        world.calendarSyncer.syncAll();

        assertThat(world.events.of(ProviderCalendarSyncedIE.class)).hasSize(1);
        assertThat(sync().lastSyncedAt()).contains(world.clock.instant());
    }

    @Test
    @Tag("OFFER-4")
    void workingHoursAndSyncedEventsArePublished() {
        theProviderIsLive();
        world.workingHoursSetter.set(new SetWorkingHoursRequest(
                GOOGLE,
                AZMAN,
                List.of(
                        new SetWorkingHoursRequest.Day("MONDAY", "08:00", "18:00"),
                        new SetWorkingHoursRequest.Day("TUESDAY", "08:00", "18:00"))));
        theProviderConnects("google-cal");
        world.calendarReader.busyIn("google-cal", TUESDAY_AFTERNOON);

        world.calendarSyncer.syncAll();

        assertThat(world.events.last(ProviderTermsChangedIE.class).workingHours())
                .containsExactly(
                        new ProviderTermsChangedIE.WorkingDay("MONDAY", "08:00", "18:00"),
                        new ProviderTermsChangedIE.WorkingDay("TUESDAY", "08:00", "18:00"));
        assertThat(world.events.last(ProviderCalendarSyncedIE.class).busy()).containsExactly(TUESDAY_AFTERNOON);
    }

    @Test
    @Tag("OFFER-4")
    void aSyncThatFreesTimeTellsReservationToo() {
        theProviderIsLive();
        theProviderConnects("google-cal");
        world.calendarReader.busyIn("google-cal", TUESDAY_AFTERNOON);
        world.calendarSyncer.syncAll();

        world.calendarReader.busyIn("google-cal");
        world.calendarSyncer.syncAll();

        assertThat(world.events.of(ProviderCalendarSyncedIE.class)).hasSize(2);
        assertThat(world.events.last(ProviderCalendarSyncedIE.class).busy()).isEmpty();
    }

    @Test
    @Tag("OFFER-5")
    void providerIsToldWhenCalendarSyncFails() {
        theProviderIsLive();
        theProviderConnects("google-cal");
        world.calendarReader.busyIn("google-cal", TUESDAY_AFTERNOON);
        world.calendarSyncer.syncAll();
        world.calendarReader.goesDown("google-cal");
        world.clock.advance(Duration.ofMinutes(5));

        world.calendarSyncer.syncAll();

        assertThat(sync().busy()).containsExactly(TUESDAY_AFTERNOON);
        assertThat(sync().failing()).isTrue();
        assertThat(world.notifier.calendarFailures()).containsExactly(azman);
        assertThat(world.events.of(ProviderCalendarSyncedIE.class)).hasSize(1);
    }

    @Test
    @Tag("OFFER-5")
    void theProviderIsToldOnceWhileTheFailureLastsAndAgainAfterItRecoversAndFailsAgain() {
        theProviderIsLive();
        theProviderConnects("google-cal");
        world.calendarReader.goesDown("google-cal");

        world.calendarSyncer.syncAll();
        world.calendarSyncer.syncAll();
        assertThat(world.notifier.calendarFailures()).hasSize(1);

        world.calendarReader.comesBack("google-cal");
        world.calendarSyncer.syncAll();
        assertThat(sync().failing()).isFalse();

        world.calendarReader.goesDown("google-cal");
        world.calendarSyncer.syncAll();
        assertThat(world.notifier.calendarFailures()).hasSize(2);
    }

    @Test
    @Tag("OFFER-5")
    void aFailedSyncOfOneProviderDoesNotStopTheOthers() {
        theProviderIsLive();
        theProviderConnects("google-cal");
        world.calendarReader.goesDown("google-cal");
        // A second provider that syncs fine.
        Provider other = Provider.restore(
                ProviderId.generate(),
                "Other Home",
                azman,
                new com.homa.provider.domain.SignInSubject(com.homa.provider.domain.SignInProvider.APPLE, "other"),
                List.of(),
                null,
                false,
                false);
        world.providers.save(other);
        CalendarSync otherSync = CalendarSync.notConnected(other.id());
        otherSync.connect(new CalendarConnection("cal-other"));
        world.calendars.save(otherSync);
        world.calendarReader.busyIn("other", THURSDAY_MORNING);

        world.calendarSyncer.syncAll();

        assertThat(world.calendars.findByProviderId(other.id()).orElseThrow().busy()).containsExactly(THURSDAY_MORNING);
        assertThat(sync().failing()).isTrue();
    }
}
