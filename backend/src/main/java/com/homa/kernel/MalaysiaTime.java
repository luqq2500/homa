package com.homa.kernel;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/** Homa runs on Malaysian time: working hours, ages and every date a person reads are in it. */
public final class MalaysiaTime {

    public static final ZoneId ZONE = ZoneId.of("Asia/Kuala_Lumpur");

    private MalaysiaTime() {}

    /** The date it is now in Malaysia. */
    public static LocalDate today(Clock clock) {
        return LocalDate.now(clock.withZone(ZONE));
    }
}
