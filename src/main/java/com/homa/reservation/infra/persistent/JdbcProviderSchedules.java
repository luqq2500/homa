package com.homa.reservation.infra.persistent;

import com.homa.kernel.TimeInterval;
import com.homa.reservation.domain.ProviderId;
import com.homa.reservation.domain.ProviderSchedule;
import com.homa.reservation.domain.ReservationId;
import com.homa.reservation.domain.WorkingDay;
import com.homa.reservation.usecase.port.out.ProviderScheduleRepository;
import com.homa.shared.persistence.Rows;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Provider schedules in Postgres, one row for each provider. The row's version says which change it is built on, so a
 * save made on top of a schedule that has changed since fails, and the first change recorded wins (RES-12).
 */
public final class JdbcProviderSchedules implements ProviderScheduleRepository {

    private record Day(String day, String from, String to) {}

    private final JdbcClient jdbc;
    private final JsonMapper json = JsonMapper.builder().build();

    public JdbcProviderSchedules(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public ProviderSchedule load(ProviderId providerId) {
        return jdbc.sql("SELECT * FROM provider_schedule WHERE provider_id = :id")
                .param("id", providerId.value())
                .query((rs, row) -> schedule(rs))
                .optional()
                .orElseGet(() -> ProviderSchedule.empty(providerId));
    }

    @Override
    public void save(ProviderSchedule schedule) {
        int changed = schedule.version() == 0 ? insert(schedule) : update(schedule);
        Rows.requireOneRow(changed, "The schedule of provider " + schedule.providerId().value());
    }

    private int insert(ProviderSchedule schedule) {
        return jdbc.sql("""
                        INSERT INTO provider_schedule (provider_id, working_hours, working_hours_as_of, busy, busy_as_of,
                                                       held, version)
                        VALUES (:id, CAST(:hours AS jsonb), :hoursAsOf, CAST(:busy AS jsonb), :busyAsOf,
                                CAST(:held AS jsonb), 1)
                        ON CONFLICT (provider_id) DO NOTHING""")
                .param("id", schedule.providerId().value())
                .param("hours", hours(schedule))
                .param("hoursAsOf", Rows.utc(schedule.workingHoursAsOf()))
                .param("busy", json.writeValueAsString(schedule.busy()))
                .param("busyAsOf", Rows.utc(schedule.busyAsOf()))
                .param("held", held(schedule))
                .update();
    }

    private int update(ProviderSchedule schedule) {
        return jdbc.sql("""
                        UPDATE provider_schedule SET
                            working_hours = CAST(:hours AS jsonb), working_hours_as_of = :hoursAsOf,
                            busy = CAST(:busy AS jsonb), busy_as_of = :busyAsOf, held = CAST(:held AS jsonb),
                            version = version + 1
                        WHERE provider_id = :id AND version = :version""")
                .param("id", schedule.providerId().value())
                .param("hours", hours(schedule))
                .param("hoursAsOf", Rows.utc(schedule.workingHoursAsOf()))
                .param("busy", json.writeValueAsString(schedule.busy()))
                .param("busyAsOf", Rows.utc(schedule.busyAsOf()))
                .param("held", held(schedule))
                .param("version", schedule.version())
                .update();
    }

    private String hours(ProviderSchedule schedule) {
        return json.writeValueAsString(schedule.workingHours().stream()
                .map(day -> new Day(day.day().name(), day.from().toString(), day.to().toString()))
                .toList());
    }

    private String held(ProviderSchedule schedule) {
        Map<String, TimeInterval> held = new LinkedHashMap<>();
        schedule.held().forEach((reservation, time) -> held.put(reservation.value(), time));
        return json.writeValueAsString(held);
    }

    private ProviderSchedule schedule(ResultSet rs) throws SQLException {
        List<Day> days = json.readValue(rs.getString("working_hours"), new TypeReference<List<Day>>() {});
        Map<String, TimeInterval> held =
                json.readValue(rs.getString("held"), new TypeReference<Map<String, TimeInterval>>() {});
        Map<ReservationId, TimeInterval> heldTime = new LinkedHashMap<>();
        held.forEach((reservation, time) -> heldTime.put(new ReservationId(reservation), time));
        return ProviderSchedule.restore(
                new ProviderId(rs.getString("provider_id")),
                days.stream()
                        .map(day -> new WorkingDay(
                                DayOfWeek.valueOf(day.day()), LocalTime.parse(day.from()), LocalTime.parse(day.to())))
                        .toList(),
                Rows.instant(rs, "working_hours_as_of"),
                json.readValue(rs.getString("busy"), new TypeReference<List<TimeInterval>>() {}),
                Rows.instant(rs, "busy_as_of"),
                heldTime,
                rs.getLong("version"));
    }
}
