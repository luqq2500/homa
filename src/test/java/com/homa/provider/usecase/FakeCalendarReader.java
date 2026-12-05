package com.homa.provider.usecase;

import com.homa.kernel.TimeInterval;
import com.homa.provider.domain.CalendarConnection;
import com.homa.provider.usecase.exception.CalendarUnavailable;
import com.homa.provider.usecase.port.out.ExternalCalendarReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The external calendars, with the busy time the test puts in them. */
final class FakeCalendarReader implements ExternalCalendarReader {

    private final Map<CalendarConnection, List<TimeInterval>> busy = new HashMap<>();
    private final Set<CalendarConnection> down = new HashSet<>();
    private final List<TimeInterval> windowsRead = new ArrayList<>();

    @Override
    public CalendarConnection connect(String authorizationCode) {
        return new CalendarConnection("cal-" + authorizationCode);
    }

    void busyIn(String authorizationCode, TimeInterval... intervals) {
        busy.put(connect(authorizationCode), List.of(intervals));
    }

    void goesDown(String authorizationCode) {
        down.add(connect(authorizationCode));
    }

    void comesBack(String authorizationCode) {
        down.remove(connect(authorizationCode));
    }

    List<TimeInterval> windowsRead() {
        return windowsRead;
    }

    @Override
    public List<TimeInterval> busyTimes(CalendarConnection calendar, TimeInterval window) {
        windowsRead.add(window);
        if (down.contains(calendar)) {
            throw new CalendarUnavailable("down", new RuntimeException("down"));
        }
        return busy.getOrDefault(calendar, List.of());
    }
}
