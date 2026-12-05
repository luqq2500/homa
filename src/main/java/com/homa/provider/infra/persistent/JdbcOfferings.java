package com.homa.provider.infra.persistent;

import com.homa.kernel.Money;
import com.homa.provider.domain.AcceptancePolicy;
import com.homa.provider.domain.Offering;
import com.homa.provider.domain.ProviderId;
import com.homa.provider.domain.WorkingDay;
import com.homa.provider.domain.WorkingHours;
import com.homa.provider.usecase.port.out.OfferingRepository;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Offerings in Postgres. Jobs, tools, cities and working hours are kept as JSON. */
public final class JdbcOfferings implements OfferingRepository {

    private record Day(String day, String from, String to) {}

    private final JdbcClient jdbc;
    private final JsonMapper json = JsonMapper.builder().build();

    public JdbcOfferings(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Offering> findByProviderId(ProviderId providerId) {
        return jdbc.sql("SELECT * FROM offering WHERE provider_id = :id")
                .param("id", providerId.value())
                .query((rs, row) -> offering(rs))
                .optional();
    }

    @Override
    public List<Offering> findByCity(String city) {
        return jdbc.sql("SELECT * FROM offering WHERE cities @> CAST(:city AS jsonb) ORDER BY provider_id")
                .param("city", json.writeValueAsString(List.of(city)))
                .query((rs, row) -> offering(rs))
                .list();
    }

    @Override
    public void save(Offering offering) {
        jdbc.sql("""
                        INSERT INTO offering (provider_id, jobs, tools, cities, hourly_rate_sen, travel_fee_sen, working_hours,
                                              acceptance_policy, minimum_notice_minutes, buffer_minutes, minimum_helpers,
                                              minimum_duration_minutes)
                        VALUES (:provider, CAST(:jobs AS jsonb), CAST(:tools AS jsonb), CAST(:cities AS jsonb), :rate, :travel,
                                CAST(:hours AS jsonb), :policy, :notice, :buffer, :helpers, :duration)
                        ON CONFLICT (provider_id) DO UPDATE SET
                            jobs = EXCLUDED.jobs, tools = EXCLUDED.tools, cities = EXCLUDED.cities,
                            hourly_rate_sen = EXCLUDED.hourly_rate_sen, travel_fee_sen = EXCLUDED.travel_fee_sen,
                            working_hours = EXCLUDED.working_hours, acceptance_policy = EXCLUDED.acceptance_policy,
                            minimum_notice_minutes = EXCLUDED.minimum_notice_minutes, buffer_minutes = EXCLUDED.buffer_minutes,
                            minimum_helpers = EXCLUDED.minimum_helpers,
                            minimum_duration_minutes = EXCLUDED.minimum_duration_minutes""")
                .param("provider", offering.providerId().value())
                .param("jobs", json.writeValueAsString(offering.jobs()))
                .param("tools", json.writeValueAsString(offering.tools()))
                .param("cities", json.writeValueAsString(offering.cities()))
                .param("rate", offering.hourlyRate().sen())
                .param("travel", offering.travelFee().sen())
                .param("hours", offering.workingHours().map(this::hoursAsJson).orElse(null))
                .param("policy", offering.policy().name())
                .param("notice", offering.minimumNotice().toMinutes())
                .param("buffer", offering.buffer().toMinutes())
                .param("helpers", offering.minimumHelpers())
                .param("duration", offering.minimumDuration().toMinutes())
                .update();
    }

    private String hoursAsJson(WorkingHours hours) {
        return json.writeValueAsString(hours.days().stream()
                .map(day -> new Day(day.day().name(), day.from().toString(), day.to().toString()))
                .toList());
    }

    private WorkingHours hoursFromJson(String text) {
        List<Day> days = json.readValue(text, new TypeReference<List<Day>>() {});
        return new WorkingHours(days.stream()
                .map(day -> new WorkingDay(DayOfWeek.valueOf(day.day()), LocalTime.parse(day.from()), LocalTime.parse(day.to())))
                .toList());
    }

    private Offering offering(ResultSet rs) throws SQLException {
        String hours = rs.getString("working_hours");
        return Offering.restore(
                new ProviderId(rs.getString("provider_id")),
                names(rs.getString("jobs")),
                names(rs.getString("tools")),
                names(rs.getString("cities")),
                Money.ofSen(rs.getLong("hourly_rate_sen")),
                Money.ofSen(rs.getLong("travel_fee_sen")),
                hours == null ? null : hoursFromJson(hours),
                AcceptancePolicy.valueOf(rs.getString("acceptance_policy")),
                Duration.ofMinutes(rs.getLong("minimum_notice_minutes")),
                Duration.ofMinutes(rs.getLong("buffer_minutes")),
                rs.getInt("minimum_helpers"),
                Duration.ofMinutes(rs.getLong("minimum_duration_minutes")));
    }

    private Set<String> names(String text) {
        return json.readValue(text, new TypeReference<Set<String>>() {});
    }
}
