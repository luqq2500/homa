package com.homa.provider.usecase.port.in;

/** Reads every provider's external calendars. A schedule calls it. */
public interface ProviderCalendarSyncer {

    void syncAll();
}
