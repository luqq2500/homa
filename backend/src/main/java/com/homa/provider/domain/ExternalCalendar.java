package com.homa.provider.domain;

/** Where a provider's other appointments come from: its Google Calendar, or any calendar with an iCal link (CAL-1). */
public record ExternalCalendar(Kind kind, String reference) {

    public enum Kind {
        GOOGLE,
        ICAL
    }
}
