package com.homa.provider.infra.persistent;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.kernel.TimeInterval;
import com.homa.provider.domain.CalendarConnection;
import com.homa.provider.domain.CalendarSync;
import com.homa.provider.domain.CheckBuilder;
import com.homa.provider.domain.Person;
import com.homa.provider.domain.Provider;
import com.homa.provider.domain.ProviderId;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class JdbcCalendarsTest {

    private static final TimeInterval TUESDAY_AFTERNOON =
            new TimeInterval(Instant.parse("2026-12-08T06:00:00Z"), Instant.parse("2026-12-08T08:00:00Z"));
    private static final TimeInterval THURSDAY_MORNING =
            new TimeInterval(Instant.parse("2026-12-10T01:00:00Z"), Instant.parse("2026-12-10T03:00:00.123456Z"));

    private final ProviderDatabase db = new ProviderDatabase();

    @Test
    @Tag("OFFER-4")
    void theConnectionsAndTheBusyTimeComeBackExactly() {
        Provider kemasHome = db.savedKemasHome();
        CalendarSync sync = CalendarSync.notConnected(kemasHome.id());
        sync.connect(new CalendarConnection("cal-google"));
        sync.connect(new CalendarConnection("cal-outlook"));
        Instant at = Instant.parse("2026-12-07T12:00:00.5Z");
        sync.synced(List.of(TUESDAY_AFTERNOON, THURSDAY_MORNING), at);
        db.calendars.save(sync);

        CalendarSync found = db.calendars.findByProviderId(kemasHome.id()).orElseThrow();

        assertThat(found.connections())
                .containsExactly(new CalendarConnection("cal-google"), new CalendarConnection("cal-outlook"));
        assertThat(found.busy()).containsExactly(TUESDAY_AFTERNOON, THURSDAY_MORNING);
        assertThat(found.lastSyncedAt()).contains(at);
        assertThat(found.failing()).isFalse();
    }

    @Test
    @Tag("OFFER-5")
    void aFailingSyncKeepsItsLastBusyTime() {
        Provider kemasHome = db.savedKemasHome();
        CalendarSync sync = CalendarSync.notConnected(kemasHome.id());
        sync.connect(new CalendarConnection("cal-google"));
        sync.synced(List.of(TUESDAY_AFTERNOON), Instant.parse("2026-12-07T12:00:00Z"));
        db.calendars.save(sync);

        CalendarSync loaded = db.calendars.findByProviderId(kemasHome.id()).orElseThrow();
        loaded.syncFailed();
        db.calendars.save(loaded);

        CalendarSync found = db.calendars.findByProviderId(kemasHome.id()).orElseThrow();
        assertThat(found.failing()).isTrue();
        assertThat(found.busy()).containsExactly(TUESDAY_AFTERNOON);
    }

    @Test
    @Tag("OFFER-4")
    void aSyncWithNoSyncYetHasNoTimeAndNoBusyTime() {
        Provider kemasHome = db.savedKemasHome();
        CalendarSync sync = CalendarSync.notConnected(kemasHome.id());
        sync.connect(new CalendarConnection("cal-google"));
        db.calendars.save(sync);

        CalendarSync found = db.calendars.findByProviderId(kemasHome.id()).orElseThrow();

        assertThat(found.lastSyncedAt()).isEmpty();
        assertThat(found.busy()).isEmpty();
    }

    @Test
    @Tag("OFFER-4")
    void onlyProvidersWithACalendarAreSynced() {
        Provider kemasHome = db.savedKemasHome();
        Person siti = CheckBuilder.siti().verifiedPerson();
        db.persons.save(siti);
        Provider sitiHome = db.savedProviderOf(siti, "Siti Home", "google-siti");
        CalendarSync connected = CalendarSync.notConnected(kemasHome.id());
        connected.connect(new CalendarConnection("cal-google"));
        db.calendars.save(connected);
        db.calendars.save(CalendarSync.notConnected(sitiHome.id()));

        assertThat(db.calendars.findAllConnected()).extracting(CalendarSync::providerId).containsExactly(kemasHome.id());
    }

    @Test
    void aCalendarSyncThatIsNotSavedIsNotFound() {
        assertThat(db.calendars.findByProviderId(ProviderId.generate())).isEmpty();
    }
}
