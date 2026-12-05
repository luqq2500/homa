package com.homa.provider.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.TimeInterval;
import com.homa.provider.domain.exception.ProviderRuleViolation;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class CalendarSyncTest {

    private final ProviderId providerId = ProviderId.generate();
    private final CalendarConnection google = new CalendarConnection("cal-google-azman");
    private final CalendarConnection outlook = new CalendarConnection("cal-outlook-azman");

    private static final TimeInterval TUESDAY_AFTERNOON =
            new TimeInterval(Instant.parse("2026-12-08T06:00:00Z"), Instant.parse("2026-12-08T08:00:00Z"));
    private static final TimeInterval THURSDAY_MORNING =
            new TimeInterval(Instant.parse("2026-12-10T01:00:00Z"), Instant.parse("2026-12-10T03:00:00Z"));
    private static final Instant FIRST_SYNC = Instant.parse("2026-12-05T04:00:00Z");
    private static final Instant SECOND_SYNC = Instant.parse("2026-12-05T05:00:00Z");

    @Test
    @Tag("OFFER-4")
    void aProviderStartsWithNoCalendarAndNoBusyTime() {
        CalendarSync sync = CalendarSync.notConnected(providerId);

        assertThat(sync.providerId()).isEqualTo(providerId);
        assertThat(sync.connections()).isEmpty();
        assertThat(sync.busy()).isEmpty();
        assertThat(sync.lastSyncedAt()).isEmpty();
        assertThat(sync.failing()).isFalse();
    }

    @Test
    @Tag("OFFER-4")
    void azmanConnectsHisExternalCalendars() {
        CalendarSync sync = CalendarSync.notConnected(providerId);

        sync.connect(google);
        sync.connect(outlook);

        assertThat(sync.connections()).containsExactly(google, outlook);
    }

    @Test
    @Tag("OFFER-4")
    void aCalendarCannotBeConnectedTwice() {
        CalendarSync sync = CalendarSync.notConnected(providerId);
        sync.connect(google);

        assertThatThrownBy(() -> sync.connect(google))
                .isInstanceOf(ProviderRuleViolation.class)
                .hasMessage("That calendar is already connected");
        assertThat(sync.connections()).containsExactly(google);
        assertThatNullPointerException().isThrownBy(() -> sync.connect(null)).withMessage("calendar");
    }

    @Test
    @Tag("OFFER-4")
    void aSyncedTuesdayAppointmentBlocksThatTime() {
        CalendarSync sync = CalendarSync.notConnected(providerId);
        sync.connect(google);

        sync.synced(List.of(TUESDAY_AFTERNOON), FIRST_SYNC);

        assertThat(sync.busy()).containsExactly(TUESDAY_AFTERNOON);
        assertThat(sync.lastSyncedAt()).contains(FIRST_SYNC);
        assertThat(sync.failing()).isFalse();
    }

    @Test
    @Tag("OFFER-4")
    void aNewSyncReplacesTheBusyTimeOfTheOldOne() {
        CalendarSync sync = CalendarSync.notConnected(providerId);
        sync.synced(List.of(TUESDAY_AFTERNOON), FIRST_SYNC);

        sync.synced(List.of(THURSDAY_MORNING), SECOND_SYNC);

        assertThat(sync.busy()).containsExactly(THURSDAY_MORNING);
        assertThat(sync.lastSyncedAt()).contains(SECOND_SYNC);
    }

    @Test
    @Tag("OFFER-5")
    void whenSyncFailsTheLastSyncedBusyTimeStaysInUse() {
        CalendarSync sync = CalendarSync.notConnected(providerId);
        sync.synced(List.of(TUESDAY_AFTERNOON), FIRST_SYNC);

        sync.syncFailed();

        assertThat(sync.busy()).containsExactly(TUESDAY_AFTERNOON);
        assertThat(sync.lastSyncedAt()).contains(FIRST_SYNC);
        assertThat(sync.failing()).isTrue();
    }

    @Test
    @Tag("OFFER-5")
    void aSyncThatWorksAgainEndsTheFailure() {
        CalendarSync sync = CalendarSync.notConnected(providerId);
        sync.syncFailed();

        sync.synced(List.of(), SECOND_SYNC);

        assertThat(sync.failing()).isFalse();
    }

    @Test
    @Tag("OFFER-4")
    void aSyncNeedsItsTime() {
        CalendarSync sync = CalendarSync.notConnected(providerId);

        assertThatNullPointerException().isThrownBy(() -> sync.synced(List.of(), null)).withMessage("at");
        assertThatNullPointerException().isThrownBy(() -> CalendarSync.notConnected(null)).withMessage("providerId");
    }

    @Test
    void theConnectionsCannotBeChangedFromOutside() {
        CalendarSync sync = CalendarSync.notConnected(providerId);
        sync.connect(google);

        assertThatThrownBy(() -> sync.connections().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> sync.busy().add(TUESDAY_AFTERNOON)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void aCalendarNeedsItsReference() {
        assertThatThrownBy(() -> new CalendarConnection(" "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("The calendar reference is required");
    }

    @Test
    void aStoredCalendarSyncComesBackAsItWas() {
        CalendarSync restored = CalendarSync.restore(
                providerId, List.of(google), List.of(TUESDAY_AFTERNOON), FIRST_SYNC, true);

        assertThat(restored.providerId()).isEqualTo(providerId);
        assertThat(restored.connections()).containsExactly(google);
        assertThat(restored.busy()).containsExactly(TUESDAY_AFTERNOON);
        assertThat(restored.lastSyncedAt()).contains(FIRST_SYNC);
        assertThat(restored.failing()).isTrue();
    }
}
