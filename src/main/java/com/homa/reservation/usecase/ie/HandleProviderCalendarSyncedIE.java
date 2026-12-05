package com.homa.reservation.usecase.ie;

import com.homa.ie.events.ProviderCalendarSyncedIE;
import com.homa.reservation.domain.ProviderId;
import com.homa.reservation.domain.ProviderSchedule;
import com.homa.reservation.usecase.port.in.ProviderCalendarSyncedIEHandler;
import com.homa.reservation.usecase.port.out.ProviderScheduleRepository;

/**
 * Keeps the time the provider's calendars say it is busy, replacing the last (OFFER-4). A reservation that already
 * holds time keeps it: a calendar that changes later does not undo it (RES-10).
 */
public final class HandleProviderCalendarSyncedIE implements ProviderCalendarSyncedIEHandler {

    private final ProviderScheduleRepository schedules;

    public HandleProviderCalendarSyncedIE(ProviderScheduleRepository schedules) {
        this.schedules = schedules;
    }

    @Override
    public void handle(ProviderCalendarSyncedIE event) {
        ProviderSchedule schedule = schedules.load(new ProviderId(event.providerId()));
        schedule.updateBusy(event.occurredAt(), event.busy());
        schedules.save(schedule);
    }
}
