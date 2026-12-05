package com.homa.reservation.domain;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Objects;

/** One day of a provider's working hours, in Malaysian time. */
public record WorkingDay(DayOfWeek day, LocalTime from, LocalTime to) {

    public WorkingDay {
        Objects.requireNonNull(day, "day");
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        if (!to.isAfter(from)) {
            throw new IllegalArgumentException("A working day must end after it starts");
        }
    }
}
