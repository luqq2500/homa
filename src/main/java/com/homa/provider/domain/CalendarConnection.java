package com.homa.provider.domain;

/** A link to one of a provider's external calendars. The credentials stay with the calendar adapter. */
public record CalendarConnection(String reference) {

    public CalendarConnection {
        Texts.require(reference, "The calendar reference");
    }
}
