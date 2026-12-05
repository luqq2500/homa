package com.homa.reservation.infra.persistent;

import com.homa.kernel.TimeInterval;
import com.homa.reservation.domain.CustomerId;
import com.homa.reservation.domain.CustomerSchedule;
import com.homa.reservation.domain.ReservationId;
import com.homa.reservation.usecase.port.out.CustomerScheduleRepository;
import com.homa.shared.persistence.Rows;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Customer schedules in Postgres, one row for each customer. The row's version says which change it is built on, so a
 * save made on top of a schedule that has changed since fails (RES-11).
 */
public final class JdbcCustomerSchedules implements CustomerScheduleRepository {

    private final JdbcClient jdbc;
    private final JsonMapper json = JsonMapper.builder().build();

    public JdbcCustomerSchedules(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public CustomerSchedule load(CustomerId customerId) {
        return jdbc.sql("SELECT * FROM customer_schedule WHERE customer_id = :id")
                .param("id", customerId.value())
                .query((rs, row) -> schedule(rs))
                .optional()
                .orElseGet(() -> CustomerSchedule.empty(customerId));
    }

    @Override
    public void save(CustomerSchedule schedule) {
        int changed = schedule.version() == 0 ? insert(schedule) : update(schedule);
        Rows.requireOneRow(changed, "The schedule of customer " + schedule.customerId().value());
    }

    private int insert(CustomerSchedule schedule) {
        return jdbc.sql("""
                        INSERT INTO customer_schedule (customer_id, held, version)
                        VALUES (:id, CAST(:held AS jsonb), 1)
                        ON CONFLICT (customer_id) DO NOTHING""")
                .param("id", schedule.customerId().value())
                .param("held", held(schedule))
                .update();
    }

    private int update(CustomerSchedule schedule) {
        return jdbc.sql("""
                        UPDATE customer_schedule SET held = CAST(:held AS jsonb), version = version + 1
                        WHERE customer_id = :id AND version = :version""")
                .param("id", schedule.customerId().value())
                .param("held", held(schedule))
                .param("version", schedule.version())
                .update();
    }

    private String held(CustomerSchedule schedule) {
        Map<String, TimeInterval> held = new LinkedHashMap<>();
        schedule.held().forEach((reservation, time) -> held.put(reservation.value(), time));
        return json.writeValueAsString(held);
    }

    private CustomerSchedule schedule(ResultSet rs) throws SQLException {
        Map<String, TimeInterval> held =
                json.readValue(rs.getString("held"), new TypeReference<Map<String, TimeInterval>>() {});
        Map<ReservationId, TimeInterval> heldTime = new LinkedHashMap<>();
        held.forEach((reservation, time) -> heldTime.put(new ReservationId(reservation), time));
        return CustomerSchedule.restore(new CustomerId(rs.getString("customer_id")), heldTime, rs.getLong("version"));
    }
}
