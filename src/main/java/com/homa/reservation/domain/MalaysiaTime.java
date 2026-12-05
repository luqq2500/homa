package com.homa.reservation.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

/** Homa runs on Malaysian time: a job's date, start and a provider's working hours are all read in it. */
public final class MalaysiaTime {

    public static final ZoneId ZONE = ZoneId.of("Asia/Kuala_Lumpur");

    private MalaysiaTime() {}

    public static Instant at(LocalDate date, LocalTime time) {
        return date.atTime(time).atZone(ZONE).toInstant();
    }
}
