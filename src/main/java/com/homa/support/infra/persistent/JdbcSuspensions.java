package com.homa.support.infra.persistent;

import com.homa.shared.persistence.Rows;
import com.homa.support.domain.ProviderId;
import com.homa.support.domain.Suspension;
import com.homa.support.usecase.port.out.SuspensionRepository;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Suspensions in Postgres. A provider cannot have two that are active: the second is refused as a change someone else made
 * first.
 */
public final class JdbcSuspensions implements SuspensionRepository {

    private final JdbcClient jdbc;

    public JdbcSuspensions(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Suspension> findActive(ProviderId provider) {
        return jdbc.sql("SELECT * FROM suspension WHERE provider_id = :provider AND lifted_at IS NULL")
                .param("provider", provider.value())
                .query((rs, row) -> Suspension.restore(
                        new ProviderId(rs.getString("provider_id")),
                        rs.getString("reason"),
                        Rows.instant(rs, "suspended_at"),
                        Rows.instant(rs, "lifted_at")))
                .optional();
    }

    @Override
    public void save(Suspension suspension) {
        int changed = suspension.active() ? insert(suspension) : lift(suspension);
        Rows.requireOneRow(changed, "Suspension of provider " + suspension.providerId().value());
    }

    private int insert(Suspension suspension) {
        return jdbc.sql("""
                        INSERT INTO suspension (provider_id, reason, suspended_at)
                        VALUES (:provider, :reason, :suspendedAt)
                        ON CONFLICT DO NOTHING""")
                .param("provider", suspension.providerId().value())
                .param("reason", suspension.reason())
                .param("suspendedAt", Rows.utc(suspension.suspendedAt()))
                .update();
    }

    private int lift(Suspension suspension) {
        return jdbc.sql("""
                        UPDATE suspension SET lifted_at = :liftedAt
                        WHERE provider_id = :provider AND lifted_at IS NULL""")
                .param("provider", suspension.providerId().value())
                .param("liftedAt", Rows.utc(suspension.liftedAt().orElseThrow()))
                .update();
    }
}
