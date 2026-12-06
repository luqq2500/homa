package com.homa.provider.usecase;

import com.homa.ie.events.ProviderCalendarSyncedIE;
import com.homa.kernel.TimeInterval;
import com.homa.provider.domain.Calendar;
import com.homa.provider.usecase.dto.ExternalCalendarSyncRequest;
import com.homa.provider.usecase.dto.ExternalCalendarSyncResponse;
import com.homa.provider.usecase.exception.ExternalCalendarUnavailable;
import com.homa.provider.usecase.exception.NoExternalCalendar;
import com.homa.provider.usecase.port.in.ExternalCalendarSync;
import com.homa.provider.usecase.port.out.CalendarRepository;
import com.homa.provider.usecase.port.out.ExternalCalendarReader;
import com.homa.provider.usecase.port.out.ProviderIEPublisher;
import com.homa.provider.usecase.port.out.ProviderNotifier;
import com.homa.provider.usecase.port.out.ProviderRepository;
import java.time.Clock;
import java.util.List;
import java.util.UUID;

public final class SyncExternalCalendar implements ExternalCalendarSync {

    private final ProviderRepository providers;
    private final CalendarRepository calendars;
    private final ExternalCalendarReader reader;
    private final ProviderNotifier notifier;
    private final ProviderIEPublisher publisher;
    private final Clock clock;

    public SyncExternalCalendar(
            ProviderRepository providers,
            CalendarRepository calendars,
            ExternalCalendarReader reader,
            ProviderNotifier notifier,
            ProviderIEPublisher publisher,
            Clock clock) {
        this.providers = providers;
        this.calendars = calendars;
        this.reader = reader;
        this.notifier = notifier;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Override
    public ExternalCalendarSyncResponse sync(ExternalCalendarSyncRequest request) {
        Providers.load(providers, request.providerId());
        Calendar calendar = calendars.of(request.providerId());
        if (calendar.external() == null) {
            throw new NoExternalCalendar("Provider " + request.providerId() + " has no external calendar");
        }
        List<TimeInterval> blocks;
        try {
            blocks = reader.busyBlocks(calendar.external());
        } catch (ExternalCalendarUnavailable unavailable) {
            calendars.save(request.providerId(), calendar.syncFailed());
            notifier.calendarSyncFailed(request.providerId());
            return new ExternalCalendarSyncResponse(false);
        }
        calendars.save(request.providerId(), calendar.synced(blocks, clock.instant()));
        publisher.publish(new ProviderCalendarSyncedIE(UUID.randomUUID(), clock.instant(), request.providerId(), blocks));
        return new ExternalCalendarSyncResponse(true);
    }
}
