package com.homa.reservation.usecase.port.in;

import com.homa.ie.events.ProviderCalendarSyncedIE;

/** Keeps the time a provider's calendars say it is busy. */
public interface ProviderCalendarSyncedIEHandler {

    void handle(ProviderCalendarSyncedIE event);
}
