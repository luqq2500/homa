package com.homa.reservation.infra.persistent;

import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import com.homa.reservation.domain.AcceptancePolicy;
import com.homa.reservation.domain.Checkout;
import com.homa.reservation.domain.CustomerId;
import com.homa.reservation.domain.HomaValues;
import com.homa.reservation.domain.HomeAddress;
import com.homa.reservation.domain.ProviderId;
import com.homa.reservation.domain.ReservationId;
import com.homa.reservation.domain.ReservationTerms;
import com.homa.shared.persistence.Rows;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Reads a checkout out of a row of the checkout table, whether the row is read on its own or with its reservation. */
final class CheckoutRows {

    private CheckoutRows() {}

    static Checkout checkout(ResultSet rs, JsonMapper json) throws SQLException {
        ReservationTerms terms = new ReservationTerms(
                Money.ofSen(rs.getLong("hourly_rate_sen")),
                rs.getInt("helpers"),
                Money.ofSen(rs.getLong("travel_fee_sen")),
                AcceptancePolicy.valueOf(rs.getString("acceptance_policy")),
                Duration.ofMinutes(rs.getLong("minimum_notice_minutes")),
                Duration.ofMinutes(rs.getLong("buffer_minutes")),
                new HomaValues(
                        Duration.ofMinutes(rs.getLong("acceptance_window_minutes")),
                        Duration.ofMinutes(rs.getLong("acceptance_lead_minutes")),
                        Duration.ofMinutes(rs.getLong("free_cancellation_minutes")),
                        Duration.ofMinutes(rs.getLong("protection_extension_minutes")),
                        json.readValue(rs.getString("completion_reminder_minutes"), new TypeReference<List<Long>>() {})
                                .stream()
                                .map(Duration::ofMinutes)
                                .toList()));
        return Checkout.restore(
                new ReservationId(rs.getString("id")),
                new CustomerId(rs.getString("customer_id")),
                new ProviderId(rs.getString("provider_id")),
                json.readValue(rs.getString("jobs"), new TypeReference<Set<String>>() {}),
                new TimeInterval(Rows.instant(rs, "job_start"), Rows.instant(rs, "job_end")),
                new HomeAddress(rs.getString("address"), rs.getString("city"), rs.getString("arrival_note")),
                terms,
                Money.ofSen(rs.getLong("total_sen")),
                Rows.instant(rs, "started_at"));
    }
}
