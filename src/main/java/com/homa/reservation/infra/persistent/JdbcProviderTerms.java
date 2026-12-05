package com.homa.reservation.infra.persistent;

import com.homa.kernel.Money;
import com.homa.reservation.domain.AcceptancePolicy;
import com.homa.reservation.domain.ProviderId;
import com.homa.reservation.domain.ProviderTerms;
import com.homa.reservation.usecase.port.out.ProviderTermsRepository;
import com.homa.shared.persistence.Rows;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** What Reservation knows of each provider's terms, in Postgres. The newest announcement replaces the last. */
public final class JdbcProviderTerms implements ProviderTermsRepository {

    private final JdbcClient jdbc;
    private final JsonMapper json = JsonMapper.builder().build();

    public JdbcProviderTerms(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<ProviderTerms> find(ProviderId providerId) {
        return jdbc.sql("SELECT * FROM provider_terms WHERE provider_id = :id")
                .param("id", providerId.value())
                .query((rs, row) -> terms(rs))
                .optional();
    }

    @Override
    public void save(ProviderTerms terms) {
        jdbc.sql("""
                        INSERT INTO provider_terms (provider_id, provider_account, reservable, jobs, cities,
                                hourly_rate_sen, travel_fee_sen, acceptance_policy, minimum_notice_minutes,
                                buffer_minutes, minimum_helpers, minimum_duration_minutes, active_helpers, as_of)
                        VALUES (:id, :account, :reservable, CAST(:jobs AS jsonb), CAST(:cities AS jsonb),
                                :rate, :travel, :policy, :notice, :buffer, :minimumHelpers, :duration, :active, :asOf)
                        ON CONFLICT (provider_id) DO UPDATE SET
                            provider_account = EXCLUDED.provider_account, reservable = EXCLUDED.reservable,
                            jobs = EXCLUDED.jobs, cities = EXCLUDED.cities,
                            hourly_rate_sen = EXCLUDED.hourly_rate_sen, travel_fee_sen = EXCLUDED.travel_fee_sen,
                            acceptance_policy = EXCLUDED.acceptance_policy,
                            minimum_notice_minutes = EXCLUDED.minimum_notice_minutes,
                            buffer_minutes = EXCLUDED.buffer_minutes, minimum_helpers = EXCLUDED.minimum_helpers,
                            minimum_duration_minutes = EXCLUDED.minimum_duration_minutes,
                            active_helpers = EXCLUDED.active_helpers, as_of = EXCLUDED.as_of""")
                .param("id", terms.id().value())
                .param("account", terms.providerAccount())
                .param("reservable", terms.reservable())
                .param("jobs", json.writeValueAsString(terms.jobs()))
                .param("cities", json.writeValueAsString(terms.cities()))
                .param("rate", terms.hourlyRate().sen())
                .param("travel", terms.travelFee().sen())
                .param("policy", terms.acceptancePolicy().name())
                .param("notice", terms.minimumNotice().toMinutes())
                .param("buffer", terms.buffer().toMinutes())
                .param("minimumHelpers", terms.minimumHelpers())
                .param("duration", terms.minimumDuration().toMinutes())
                .param("active", terms.activeHelpers())
                .param("asOf", Rows.utc(terms.asOf()))
                .update();
    }

    private ProviderTerms terms(ResultSet rs) throws SQLException {
        return new ProviderTerms(
                new ProviderId(rs.getString("provider_id")),
                rs.getString("provider_account"),
                rs.getBoolean("reservable"),
                json.readValue(rs.getString("jobs"), new TypeReference<Set<String>>() {}),
                json.readValue(rs.getString("cities"), new TypeReference<Set<String>>() {}),
                Money.ofSen(rs.getLong("hourly_rate_sen")),
                Money.ofSen(rs.getLong("travel_fee_sen")),
                AcceptancePolicy.valueOf(rs.getString("acceptance_policy")),
                Duration.ofMinutes(rs.getLong("minimum_notice_minutes")),
                Duration.ofMinutes(rs.getLong("buffer_minutes")),
                rs.getInt("minimum_helpers"),
                Duration.ofMinutes(rs.getLong("minimum_duration_minutes")),
                rs.getInt("active_helpers"),
                Rows.instant(rs, "as_of"));
    }
}
