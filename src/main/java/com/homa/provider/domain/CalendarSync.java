package com.homa.provider.domain;

import com.homa.kernel.TimeInterval;
import com.homa.provider.domain.exception.ProviderRuleViolation;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * A provider's external calendars and the busy time last read from them. Busy time makes that time unavailable
 * (OFFER-4). When a sync fails, the last busy time stays in use (OFFER-5).
 */
public final class CalendarSync {

    private final ProviderId providerId;
    private final List<CalendarConnection> connections;
    private List<TimeInterval> busy;
    private Instant lastSyncedAt;
    private boolean failing;

    private CalendarSync(
            ProviderId providerId,
            List<CalendarConnection> connections,
            List<TimeInterval> busy,
            Instant lastSyncedAt,
            boolean failing) {
        this.providerId = Objects.requireNonNull(providerId, "providerId");
        this.connections = new ArrayList<>(connections);
        this.busy = List.copyOf(busy);
        this.lastSyncedAt = lastSyncedAt;
        this.failing = failing;
    }

    /** A provider that has not connected a calendar yet. */
    public static CalendarSync notConnected(ProviderId providerId) {
        return new CalendarSync(providerId, List.of(), List.of(), null, false);
    }

    /** Rebuilds a stored calendar sync. */
    public static CalendarSync restore(
            ProviderId providerId,
            List<CalendarConnection> connections,
            List<TimeInterval> busy,
            Instant lastSyncedAt,
            boolean failing) {
        return new CalendarSync(providerId, connections, busy, lastSyncedAt, failing);
    }

    public void connect(CalendarConnection calendar) {
        Objects.requireNonNull(calendar, "calendar");
        if (connections.contains(calendar)) {
            throw new ProviderRuleViolation("That calendar is already connected");
        }
        connections.add(calendar);
    }

    /** A sync worked: its busy time replaces the old, and the sync is healthy again. */
    public void synced(List<TimeInterval> newBusy, Instant at) {
        this.busy = List.copyOf(newBusy);
        this.lastSyncedAt = Objects.requireNonNull(at, "at");
        this.failing = false;
    }

    /** A sync failed: the busy time from the last sync that worked stays in use. */
    public void syncFailed() {
        this.failing = true;
    }

    public ProviderId providerId() {
        return providerId;
    }

    public List<CalendarConnection> connections() {
        return Collections.unmodifiableList(connections);
    }

    public List<TimeInterval> busy() {
        return busy;
    }

    public Optional<Instant> lastSyncedAt() {
        return Optional.ofNullable(lastSyncedAt);
    }

    public boolean failing() {
        return failing;
    }
}
