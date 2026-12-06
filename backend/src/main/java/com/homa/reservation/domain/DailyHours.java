package com.homa.reservation.domain;

import java.time.LocalTime;

/** The hours a provider works on one day, in Malaysian time. */
public record DailyHours(LocalTime start, LocalTime end) {

    /** A day the provider doesn't work: no time at all. */
    public static final DailyHours NONE = new DailyHours(LocalTime.MIDNIGHT, LocalTime.MIDNIGHT);
}
