package com.homa.reservation.domain;

import com.homa.kernel.TimeInterval;
import com.homa.reservation.domain.exception.CannotReserve;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** One homeowner's reservations: no two Requested or Reserved reservations may have overlapping job times (RES-11). */
public final class HomeownerSchedule {

    private final HomeownerId homeownerId;
    private final Map<ReservationId, TimeInterval> held;
    private final long version;

    private HomeownerSchedule(HomeownerId homeownerId, Map<ReservationId, TimeInterval> held, long version) {
        this.homeownerId = Objects.requireNonNull(homeownerId, "homeownerId");
        this.held = new LinkedHashMap<>(held);
        this.version = version;
    }

    public static HomeownerSchedule empty(HomeownerId homeownerId) {
        return new HomeownerSchedule(homeownerId, Map.of(), 0);
    }

    public static HomeownerSchedule restore(HomeownerId homeownerId, Map<ReservationId, TimeInterval> held, long version) {
        return new HomeownerSchedule(homeownerId, held, version);
    }

    /** Fails if the homeowner already has a Requested or Reserved reservation whose job time overlaps this one. */
    public void ensureFree(TimeInterval job) {
        if (held.values().stream().anyMatch(job::overlaps)) {
            throw new CannotReserve(
                    RejectionReason.HOMEOWNER_BUSY, "You already have a reservation that overlaps that time");
        }
    }

    /** Holds the job time for a reservation. Holding the same reservation again changes nothing. */
    public void claim(ReservationId reservation, TimeInterval job) {
        if (held.containsKey(reservation)) {
            return;
        }
        ensureFree(job);
        held.put(reservation, job);
    }

    /** Frees the time a reservation held, when it ends. */
    public void release(ReservationId reservation) {
        held.remove(reservation);
    }

    public HomeownerId homeownerId() {
        return homeownerId;
    }

    public Map<ReservationId, TimeInterval> held() {
        return Collections.unmodifiableMap(held);
    }

    public long version() {
        return version;
    }
}
