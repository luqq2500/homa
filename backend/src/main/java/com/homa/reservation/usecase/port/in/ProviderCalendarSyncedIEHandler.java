package com.homa.reservation.usecase.port.in;

import com.homa.ie.events.ProviderCalendarSyncedIE;

/** Reservation's read model of the provider follows its synced events (CAL-1, CAL-4, RES-2). */
public interface ProviderCalendarSyncedIEHandler {

    void handle(ProviderCalendarSyncedIE event);
}
