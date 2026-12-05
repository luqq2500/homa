package com.homa.provider.infra.persistent;

import com.homa.kernel.TimeInterval;
import com.homa.provider.domain.CalendarConnection;
import com.homa.provider.domain.CalendarSync;
import com.homa.provider.domain.ProviderId;
import com.homa.provider.usecase.port.out.CalendarSyncRepository;
import com.homa.shared.persistence.Rows;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Calendar syncs in Postgres. The connections and the busy time are kept as JSON. */
public final class JdbcCalendars implements CalendarSyncRepository {

    private final JdbcClient jdbc;
    private final JsonMapper json = JsonMapper.builder().build();

    public JdbcCalendars(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<CalendarSync> findByProviderId(ProviderId providerId) {
        return jdbc.sql("SELECT * FROM calendar_sync WHERE provider_id = :id")
                .param("id", providerId.value())
                .query((rs, row) -> sync(rs))
                .optional();
    }

    @Override
    public List<CalendarSync> findAllConnected() {
        return jdbc.sql("SELECT * FROM calendar_sync WHERE jsonb_array_length(connections) > 0 ORDER BY provider_id")
                .query((rs, row) -> sync(rs))
                .list();
    }

    @Override
    public void save(CalendarSync sync) {
        jdbc.sql("""
                        INSERT INTO calendar_sync (provider_id, connections, busy, last_synced_at, failing)
                        VALUES (:provider, CAST(:connections AS jsonb), CAST(:busy AS jsonb), :lastSyncedAt, :failing)
                        ON CONFLICT (provider_id) DO UPDATE SET
                            connections = EXCLUDED.connections, busy = EXCLUDED.busy,
                            last_synced_at = EXCLUDED.last_synced_at, failing = EXCLUDED.failing""")
                .param("provider", sync.providerId().value())
                .param("connections", json.writeValueAsString(
                        sync.connections().stream().map(CalendarConnection::reference).toList()))
                .param("busy", json.writeValueAsString(sync.busy()))
                .param("lastSyncedAt", Rows.utc(sync.lastSyncedAt().orElse(null)))
                .param("failing", sync.failing())
                .update();
    }

    private CalendarSync sync(ResultSet rs) throws SQLException {
        List<String> references = json.readValue(rs.getString("connections"), new TypeReference<List<String>>() {});
        List<TimeInterval> busy = json.readValue(rs.getString("busy"), new TypeReference<List<TimeInterval>>() {});
        return CalendarSync.restore(
                new ProviderId(rs.getString("provider_id")),
                references.stream().map(CalendarConnection::new).toList(),
                busy,
                Rows.instant(rs, "last_synced_at"),
                rs.getBoolean("failing"));
    }
}
