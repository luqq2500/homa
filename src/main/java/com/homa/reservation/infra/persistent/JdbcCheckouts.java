package com.homa.reservation.infra.persistent;

import com.homa.kernel.TimeInterval;
import com.homa.reservation.domain.Checkout;
import com.homa.reservation.domain.ReservationId;
import com.homa.reservation.usecase.port.out.CheckoutRepository;
import com.homa.shared.persistence.Rows;
import java.time.Duration;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.json.JsonMapper;

/** Checkouts in Postgres. A checkout never changes, so a save only ever adds one. */
public final class JdbcCheckouts implements CheckoutRepository {

    private final JdbcClient jdbc;
    private final JsonMapper json = JsonMapper.builder().build();

    public JdbcCheckouts(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Checkout> find(ReservationId id) {
        return jdbc.sql("SELECT * FROM checkout WHERE id = :id")
                .param("id", id.value())
                .query((rs, row) -> CheckoutRows.checkout(rs, json))
                .optional();
    }

    @Override
    public void save(Checkout checkout) {
        jdbc.sql("""
                        INSERT INTO checkout (id, customer_id, provider_id, jobs, job_start, job_end, address, city,
                                arrival_note, hourly_rate_sen, helpers, travel_fee_sen, acceptance_policy,
                                minimum_notice_minutes, buffer_minutes, acceptance_window_minutes,
                                acceptance_lead_minutes, free_cancellation_minutes, protection_extension_minutes, completion_reminder_minutes,
                                total_sen, started_at)
                        VALUES (:id, :customer, :provider, CAST(:jobs AS jsonb), :jobStart, :jobEnd, :address, :city,
                                :arrivalNote, :rate, :helpers, :travel, :policy, :notice, :buffer, :window, :lead,
                                :freeCancellation, :protection, CAST(:reminders AS jsonb), :total, :startedAt)
                        ON CONFLICT (id) DO NOTHING""")
                .param("id", checkout.id().value())
                .param("customer", checkout.customerId().value())
                .param("provider", checkout.providerId().value())
                .param("jobs", json.writeValueAsString(checkout.jobs()))
                .param("jobStart", Rows.utc(checkout.job().start()))
                .param("jobEnd", Rows.utc(checkout.job().end()))
                .param("address", checkout.address().address())
                .param("city", checkout.address().city())
                .param("arrivalNote", checkout.address().arrivalNote())
                .param("rate", checkout.terms().hourlyRate().sen())
                .param("helpers", checkout.terms().helpers())
                .param("travel", checkout.terms().travelFee().sen())
                .param("policy", checkout.terms().acceptancePolicy().name())
                .param("notice", checkout.terms().minimumNotice().toMinutes())
                .param("buffer", checkout.terms().buffer().toMinutes())
                .param("window", checkout.terms().homa().acceptanceWindow().toMinutes())
                .param("lead", checkout.terms().homa().acceptanceLead().toMinutes())
                .param("freeCancellation", checkout.terms().homa().freeCancellationCutoff().toMinutes())
                .param("protection", checkout.terms().homa().protectionWindowExtension().toMinutes())
                .param("reminders", json.writeValueAsString(checkout.terms().homa().completionReminders().stream()
                        .map(Duration::toMinutes)
                        .toList()))
                .param("total", checkout.total().sen())
                .param("startedAt", Rows.utc(checkout.startedAt()))
                .update();
    }
}
