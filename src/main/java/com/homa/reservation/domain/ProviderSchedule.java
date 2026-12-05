package com.homa.reservation.domain;

import com.homa.kernel.TimeInterval;
import com.homa.reservation.domain.exception.CannotReserve;
import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * One provider's time: when it works, when its external calendars say it is busy, and the time held by every Requested
 * or Reserved reservation, from the job start until the job end plus the buffer (RES-10). A provider has one
 * reservation at a time. Claims are decided here in the order they are recorded, so when several homeowners pay for the
 * same time, the first confirmed payment wins (RES-12).
 */
public final class ProviderSchedule {

    private final ProviderId providerId;
    private List<WorkingDay> workingHours;
    private Instant workingHoursAsOf;
    private List<TimeInterval> busy;
    private Instant busyAsOf;
    private final Map<ReservationId, TimeInterval> held;
    private final long version;

    private ProviderSchedule(
            ProviderId providerId,
            List<WorkingDay> workingHours,
            Instant workingHoursAsOf,
            List<TimeInterval> busy,
            Instant busyAsOf,
            Map<ReservationId, TimeInterval> held,
            long version) {
        this.providerId = Objects.requireNonNull(providerId, "providerId");
        this.workingHours = List.copyOf(workingHours);
        this.workingHoursAsOf = Objects.requireNonNull(workingHoursAsOf, "workingHoursAsOf");
        this.busy = List.copyOf(busy);
        this.busyAsOf = Objects.requireNonNull(busyAsOf, "busyAsOf");
        this.held = new LinkedHashMap<>(held);
        this.version = version;
    }

    /** A provider Homa has just heard of: it works no hours yet, so nothing is free. */
    public static ProviderSchedule empty(ProviderId providerId) {
        return new ProviderSchedule(
                providerId, List.of(), Instant.EPOCH, List.of(), Instant.EPOCH, Map.of(), 0);
    }

    /** Rebuilds a stored schedule. {@code held} keeps each reservation's held time, buffer included. */
    public static ProviderSchedule restore(
            ProviderId providerId,
            List<WorkingDay> workingHours,
            Instant workingHoursAsOf,
            List<TimeInterval> busy,
            Instant busyAsOf,
            Map<ReservationId, TimeInterval> held,
            long version) {
        return new ProviderSchedule(providerId, workingHours, workingHoursAsOf, busy, busyAsOf, held, version);
    }

    /** The provider's working hours as of {@code asOf}. An announcement older than the one in use is ignored. */
    public void updateWorkingHours(Instant asOf, List<WorkingDay> days) {
        if (asOf.isBefore(workingHoursAsOf)) {
            return;
        }
        this.workingHours = List.copyOf(days);
        this.workingHoursAsOf = asOf;
    }

    /** The provider's busy time as of {@code asOf}, replacing the last. An older sync than the one in use is ignored. */
    public void updateBusy(Instant asOf, List<TimeInterval> intervals) {
        if (asOf.isBefore(busyAsOf)) {
            return;
        }
        this.busy = List.copyOf(intervals);
        this.busyAsOf = asOf;
    }

    /**
     * Fails unless the job falls within working hours (RES-4), clear of busy time, and clear of every held time
     * including its buffer, with its own buffer after it (RES-10).
     */
    public void ensureFree(TimeInterval job, Duration buffer) {
        if (!worksDuring(job)) {
            throw new CannotReserve(RejectionReason.SLOT_TAKEN, "The provider does not work at that time");
        }
        if (busy.stream().anyMatch(job::overlaps)) {
            throw new CannotReserve(RejectionReason.SLOT_TAKEN, "The provider is busy at that time");
        }
        TimeInterval wanted = job.endingLaterBy(buffer);
        if (held.values().stream().anyMatch(wanted::overlaps)) {
            throw new CannotReserve(RejectionReason.SLOT_TAKEN, "The provider already has a reservation at that time");
        }
    }

    /** Holds the job time and its buffer for a reservation. Holding the same reservation again changes nothing. */
    public void claim(ReservationId reservation, TimeInterval job, Duration buffer) {
        if (held.containsKey(reservation)) {
            return;
        }
        ensureFree(job, buffer);
        held.put(reservation, job.endingLaterBy(buffer));
    }

    /** Frees the time a reservation held, when it ends. Releasing a reservation that holds nothing changes nothing. */
    public void release(ReservationId reservation) {
        held.remove(reservation);
    }

    private boolean worksDuring(TimeInterval job) {
        ZonedDateTime start = job.start().atZone(MalaysiaTime.ZONE);
        ZonedDateTime end = job.end().atZone(MalaysiaTime.ZONE);
        if (!start.toLocalDate().equals(end.toLocalDate())) {
            return false;
        }
        return workingHours.stream()
                .anyMatch(day -> day.day() == start.getDayOfWeek()
                        && !start.toLocalTime().isBefore(day.from())
                        && !end.toLocalTime().isAfter(day.to()));
    }

    public ProviderId providerId() {
        return providerId;
    }

    public List<WorkingDay> workingHours() {
        return workingHours;
    }

    public Instant workingHoursAsOf() {
        return workingHoursAsOf;
    }

    public List<TimeInterval> busy() {
        return busy;
    }

    public Instant busyAsOf() {
        return busyAsOf;
    }

    /** Each held reservation's time, buffer included. */
    public Map<ReservationId, TimeInterval> held() {
        return Collections.unmodifiableMap(held);
    }

    public long version() {
        return version;
    }
}
