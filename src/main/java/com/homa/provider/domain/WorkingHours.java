package com.homa.provider.domain;

import java.time.DayOfWeek;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** The days and hours a provider works (OFFER-4), each day at most once. */
public record WorkingHours(List<WorkingDay> days) {

    public WorkingHours {
        Objects.requireNonNull(days, "days");
        days = List.copyOf(days);
        if (days.isEmpty()) {
            throw new IllegalArgumentException("A provider works at least one day");
        }
        Set<DayOfWeek> seen = new HashSet<>();
        for (WorkingDay day : days) {
            if (!seen.add(day.day())) {
                throw new IllegalArgumentException("A day can be listed only once: " + day.day());
            }
        }
    }
}
