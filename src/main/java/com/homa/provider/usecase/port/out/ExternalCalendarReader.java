package com.homa.provider.usecase.port.out;

import com.homa.kernel.TimeInterval;
import com.homa.provider.domain.CalendarConnection;
import java.util.List;

/** A provider's external calendars. */
public interface ExternalCalendarReader {

    /** Connects a calendar the provider authorised, and returns the reference to it. */
    CalendarConnection connect(String authorizationCode);

    /** The time that is busy in the calendar during the window. Throws CalendarUnavailable when it cannot be read. */
    List<TimeInterval> busyTimes(CalendarConnection calendar, TimeInterval window);
}
