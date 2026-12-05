package com.homa.provider.infra.transport.client;

import com.homa.shared.gateway.GatewayHttp;
import com.homa.shared.gateway.GatewayFailure;
import com.homa.kernel.TimeInterval;
import com.homa.provider.domain.CalendarConnection;
import com.homa.provider.usecase.exception.CalendarUnavailable;
import com.homa.provider.usecase.port.out.ExternalCalendarReader;
import java.time.Instant;
import java.util.List;

/**
 * Talks to the calendar gateway, which fronts the calendar services and keeps the provider's access to them.
 *
 * <pre>
 * POST /calendars/connect  {"authorizationCode": "..."}  -> {"calendarReference": "cal_..."}
 * POST /calendars/busy     {"calendarReference": "...", "from": "...", "to": "..."}
 *   -> {"busy": [{"start": "2026-12-08T06:00:00Z", "end": "2026-12-08T08:00:00Z"}]}
 * </pre>
 */
public final class CalendarGatewayClient implements ExternalCalendarReader {

    record ConnectRequest(String authorizationCode) {}

    record ConnectResponse(String calendarReference) {}

    record BusyRequest(String calendarReference, Instant from, Instant to) {}

    record BusyResponse(List<TimeInterval> busy) {}

    private final GatewayHttp gateway;

    public CalendarGatewayClient(String baseUrl, String apiKey) {
        this.gateway = new GatewayHttp("calendar gateway", baseUrl, apiKey);
    }

    @Override
    public CalendarConnection connect(String authorizationCode) {
        return gateway.post(
                "/calendars/connect",
                new ConnectRequest(authorizationCode),
                ConnectResponse.class,
                response -> new CalendarConnection(response.calendarReference()));
    }

    @Override
    public List<TimeInterval> busyTimes(CalendarConnection calendar, TimeInterval window) {
        try {
            return gateway.post(
                    "/calendars/busy",
                    new BusyRequest(calendar.reference(), window.start(), window.end()),
                    BusyResponse.class,
                    BusyResponse::busy);
        } catch (GatewayFailure e) {
            throw new CalendarUnavailable("The calendar " + calendar.reference() + " could not be read", e);
        }
    }
}
