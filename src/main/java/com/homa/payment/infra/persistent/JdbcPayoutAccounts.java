package com.homa.payment.infra.persistent;

import com.homa.payment.domain.PayoutAccount;
import com.homa.payment.domain.ProviderId;
import com.homa.payment.usecase.port.out.PayoutAccountRepository;
import com.homa.shared.persistence.Rows;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The payout account each provider is paid to, in Postgres. */
public final class JdbcPayoutAccounts implements PayoutAccountRepository {

    private final JdbcClient jdbc;

    public JdbcPayoutAccounts(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<PayoutAccount> find(ProviderId providerId) {
        return jdbc.sql("SELECT * FROM payout_account WHERE provider_id = :id")
                .param("id", providerId.value())
                .query((rs, row) -> new PayoutAccount(
                        new ProviderId(rs.getString("provider_id")),
                        rs.getString("reference"),
                        rs.getBoolean("verified"),
                        Rows.instant(rs, "as_of")))
                .optional();
    }

    @Override
    public void save(PayoutAccount account) {
        jdbc.sql("""
                        INSERT INTO payout_account (provider_id, reference, verified, as_of)
                        VALUES (:id, :reference, :verified, :asOf)
                        ON CONFLICT (provider_id) DO UPDATE
                        SET reference = :reference, verified = :verified, as_of = :asOf""")
                .param("id", account.providerId().value())
                .param("reference", account.reference())
                .param("verified", account.verified())
                .param("asOf", Rows.utc(account.asOf()))
                .update();
    }
}
