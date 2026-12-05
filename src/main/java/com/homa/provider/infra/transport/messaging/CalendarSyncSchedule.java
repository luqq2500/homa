package com.homa.provider.infra.transport.messaging;

import com.homa.provider.usecase.port.in.ProviderCalendarSyncer;
import org.springframework.scheduling.annotation.Scheduled;

/** Reads every provider's external calendars on a fixed delay, so busy time stays current (OFFER-4). */
public class CalendarSyncSchedule {

    private final ProviderCalendarSyncer syncer;

    public CalendarSyncSchedule(ProviderCalendarSyncer syncer) {
        this.syncer = syncer;
    }

    @Scheduled(fixedDelayString = "${homa.provider.calendar-sync-delay:PT15M}")
    public void run() {
        syncer.syncAll();
    }
}
