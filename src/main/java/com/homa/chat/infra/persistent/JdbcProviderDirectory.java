package com.homa.chat.infra.persistent;

import com.homa.chat.domain.ProviderId;
import com.homa.chat.usecase.port.out.ProviderDirectory;
import com.homa.shared.persistence.Rows;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The providers Chat knows, in Postgres. The newest announcement replaces the last. */
public final class JdbcProviderDirectory implements ProviderDirectory {

    private final JdbcClient jdbc;

    public JdbcProviderDirectory(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Entry> find(ProviderId id) {
        return jdbc.sql("SELECT * FROM chat_provider WHERE provider_id = :id")
                .param("id", id.value())
                .query((rs, i) -> entry(rs))
                .optional();
    }

    @Override
    public Optional<Entry> findByAccount(String account) {
        return jdbc.sql("SELECT * FROM chat_provider WHERE account = :account")
                .param("account", account)
                .query((rs, i) -> entry(rs))
                .optional();
    }

    @Override
    public void save(Entry entry) {
        jdbc.sql("""
                        INSERT INTO chat_provider (provider_id, account, reservable, as_of)
                        VALUES (:id, :account, :reservable, :asOf)
                        ON CONFLICT (provider_id) DO UPDATE SET
                            account = EXCLUDED.account, reservable = EXCLUDED.reservable, as_of = EXCLUDED.as_of""")
                .param("id", entry.id().value())
                .param("account", entry.account())
                .param("reservable", entry.reservable())
                .param("asOf", Rows.utc(entry.asOf()))
                .update();
    }

    private static Entry entry(ResultSet rs) throws SQLException {
        return new Entry(
                new ProviderId(rs.getString("provider_id")),
                rs.getString("account"),
                rs.getBoolean("reservable"),
                Rows.instant(rs, "as_of"));
    }
}
