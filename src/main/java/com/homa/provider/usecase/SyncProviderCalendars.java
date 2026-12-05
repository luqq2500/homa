package com.homa.provider.usecase;

import com.homa.kernel.TimeInterval;
import com.homa.provider.domain.CalendarConnection;
import com.homa.provider.domain.CalendarSync;
import com.homa.provider.domain.Provider;
import com.homa.provider.usecase.exception.CalendarUnavailable;
import com.homa.provider.usecase.port.in.ProviderCalendarSyncer;
import com.homa.provider.usecase.port.out.CalendarSyncRepository;
import com.homa.provider.usecase.port.out.ExternalCalendarReader;
import com.homa.provider.usecase.port.out.ProviderNotifier;
import com.homa.provider.usecase.port.out.ProviderRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 * Reads every provider's calendars on a schedule (OFFER-4). When one cannot be read, the last busy time stays in use
 * and the provider is told once, when it starts to fail (OFFER-5).
 */
public final class SyncProviderCalendars implements ProviderCalendarSyncer {

    private final CalendarSyncRepository calendars;
    private final ProviderRepository providers;
    private final ExternalCalendarReader reader;
    private final ProviderNotifier notifier;
    private final ProviderAnnouncer announcer;
    private final Clock clock;
    private final Duration horizon;

    /** {@code horizon} is how far ahead the busy time is read. */
    public SyncProviderCalendars(
            CalendarSyncRepository calendars,
            ProviderRepository providers,
            ExternalCalendarReader reader,
            ProviderNotifier notifier,
            ProviderAnnouncer announcer,
            Clock clock,
            Duration horizon) {
        this.calendars = calendars;
        this.providers = providers;
        this.reader = reader;
        this.notifier = notifier;
        this.announcer = announcer;
        this.clock = clock;
        this.horizon = horizon;
    }

    @Override
    public void syncAll() {
        Instant now = clock.instant();
        TimeInterval window = new TimeInterval(now, now.plus(horizon));
        for (CalendarSync sync : calendars.findAllConnected()) {
            boolean wasFailing = sync.failing();
            List<TimeInterval> before = sync.busy();
            try {
                sync.synced(busyTimesOf(sync, window), now);
                calendars.save(sync);
                if (!new HashSet<>(before).equals(new HashSet<>(sync.busy()))) {
                    announcer.calendarSynced(sync);
                }
            } catch (CalendarUnavailable e) {
                sync.syncFailed();
                calendars.save(sync);
                if (!wasFailing) {
                    Provider provider = providers.findById(sync.providerId()).orElseThrow();
                    notifier.calendarSyncFailed(provider.personId());
                }
            }
        }
    }

    private List<TimeInterval> busyTimesOf(CalendarSync sync, TimeInterval window) {
        List<TimeInterval> busy = new ArrayList<>();
        for (CalendarConnection calendar : sync.connections()) {
            busy.addAll(reader.busyTimes(calendar, window));
        }
        return busy;
    }
}
