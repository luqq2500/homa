package com.homa.reservation.usecase.ie;

import com.homa.ie.events.ProviderCalendarSyncedIE;
import com.homa.reservation.usecase.port.in.ProviderCalendarSyncedIEHandler;
import com.homa.reservation.usecase.port.out.ProviderCapacityRepository;

public final class HandleProviderCalendarSyncedIE implements ProviderCalendarSyncedIEHandler {

    private final ProviderCapacityRepository capacities;

    public HandleProviderCalendarSyncedIE(ProviderCapacityRepository capacities) {
        this.capacities = capacities;
    }

    @Override
    public void handle(ProviderCalendarSyncedIE event) {
        capacities.find(event.providerId()).ifPresent(c -> capacities.save(c.withBusyBlocks(event.busyBlocks())));
    }
}
