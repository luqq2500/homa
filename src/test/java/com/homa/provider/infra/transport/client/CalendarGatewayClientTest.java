package com.homa.provider.infra.transport.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.TimeInterval;
import com.homa.provider.domain.CalendarConnection;
import com.homa.provider.usecase.exception.CalendarUnavailable;
import java.time.Instant;
import com.homa.testsupport.StubGateway;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class CalendarGatewayClientTest {

    private static final TimeInterval WINDOW =
            new TimeInterval(Instant.parse("2026-12-07T12:00:00Z"), Instant.parse("2027-02-05T12:00:00Z"));

    @Test
    @Tag("OFFER-4")
    void anAuthorisedCalendarIsConnectedAndGivesBackItsReference() {
        try (StubGateway gateway = new StubGateway()
                .answers("/calendars/connect", 200, "{\"calendarReference\": \"cal_azman\"}")) {
            CalendarGatewayClient client = new CalendarGatewayClient(gateway.url(), "secret-key");

            assertThat(client.connect("code-123")).isEqualTo(new CalendarConnection("cal_azman"));
            assertThat(gateway.lastReceived().body()).isEqualTo("{\"authorizationCode\":\"code-123\"}");
        }
    }

    @Test
    @Tag("OFFER-4")
    void theBusyTimeInTheWindowComesBackAsTimeIntervals() {
        String busy = """
                {"busy": [{"start": "2026-12-08T06:00:00Z", "end": "2026-12-08T08:00:00Z"}]}""";
        try (StubGateway gateway = new StubGateway().answers("/calendars/busy", 200, busy)) {
            CalendarGatewayClient client = new CalendarGatewayClient(gateway.url(), "k");

            assertThat(client.busyTimes(new CalendarConnection("cal_azman"), WINDOW))
                    .containsExactly(new TimeInterval(
                            Instant.parse("2026-12-08T06:00:00Z"), Instant.parse("2026-12-08T08:00:00Z")));
            assertThat(gateway.lastReceived().body())
                    .isEqualTo("{\"calendarReference\":\"cal_azman\",\"from\":\"2026-12-07T12:00:00Z\",\"to\":\"2027-02-05T12:00:00Z\"}");
        }
    }

    @Test
    @Tag("OFFER-5")
    void aCalendarThatCannotBeReadIsUnavailable() {
        try (StubGateway gateway = new StubGateway().answers("/calendars/busy", 502, "{}")) {
            CalendarGatewayClient client = new CalendarGatewayClient(gateway.url(), "k");

            assertThatThrownBy(() -> client.busyTimes(new CalendarConnection("cal_azman"), WINDOW))
                    .isInstanceOf(CalendarUnavailable.class)
                    .hasMessage("The calendar cal_azman could not be read");
        }
    }

    @Test
    @Tag("OFFER-5")
    void aGatewayThatCannotBeReachedMakesTheCalendarUnavailable() {
        CalendarGatewayClient client = new CalendarGatewayClient("http://127.0.0.1:1", "k");

        assertThatThrownBy(() -> client.busyTimes(new CalendarConnection("cal_azman"), WINDOW))
                .isInstanceOf(CalendarUnavailable.class);
    }
}
