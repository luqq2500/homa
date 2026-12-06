package com.homa.provider.domain;

import java.time.LocalTime;

/** The hours a provider works on one day, in Malaysian time. */
public record DailyHours(LocalTime start, LocalTime end) {

    public DailyHours {
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("Working hours must end after they start: " + start + " to " + end);
        }
    }
}
