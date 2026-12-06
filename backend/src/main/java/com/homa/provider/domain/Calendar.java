package com.homa.provider.domain;

import com.homa.kernel.TimeInterval;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * A provider's calendar inputs: working days and hours (CAL-1), the buffer between jobs (CAL-2) and the busy time
 * synced from its external calendar (CAL-1, CAL-4). What is held on top of them is Reservation's (CAL-3).
 */
public record Calendar(
        Map<DayOfWeek, DailyHours> workingHours,
        Duration buffer,
        ExternalCalendar external,
        List<TimeInterval> busyBlocks,
        Instant lastSyncedAt,
        boolean lastSyncFailed) {

    public static final Duration DEFAULT_BUFFER = Duration.ofMinutes(30);

    public Calendar {
        workingHours = Map.copyOf(workingHours);
        busyBlocks = List.copyOf(busyBlocks);
        if (buffer.isNegative()) {
            throw new IllegalArgumentException("A buffer can't be negative");
        }
    }

    /** A new provider works on no day, keeps Homa's default buffer and has synced nothing. */
    public static Calendar initial() {
        return new Calendar(Map.of(), DEFAULT_BUFFER, null, List.of(), null, false);
    }

    public Calendar withWorkingHours(Map<DayOfWeek, DailyHours> hours) {
        return new Calendar(hours, buffer, external, busyBlocks, lastSyncedAt, lastSyncFailed);
    }

    public Calendar withBuffer(Duration newBuffer) {
        return new Calendar(workingHours, newBuffer, external, busyBlocks, lastSyncedAt, lastSyncFailed);
    }

    public Calendar syncingWith(ExternalCalendar source) {
        return new Calendar(workingHours, buffer, source, busyBlocks, lastSyncedAt, lastSyncFailed);
    }

    /** The synced events replace what was synced before: they make that time unavailable. */
    public Calendar synced(List<TimeInterval> blocks, Instant at) {
        return new Calendar(workingHours, buffer, external, blocks, at, false);
    }

    /** Homa keeps using the last synced calendar; a clash it causes is the provider's to resolve (CAL-4). */
    public Calendar syncFailed() {
        return new Calendar(workingHours, buffer, external, busyBlocks, lastSyncedAt, true);
    }
}
