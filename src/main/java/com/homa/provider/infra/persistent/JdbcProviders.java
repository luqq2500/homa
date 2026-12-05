package com.homa.provider.infra.persistent;

import com.homa.provider.domain.AccountReference;
import com.homa.provider.domain.Helper;
import com.homa.provider.domain.HelperStatus;
import com.homa.provider.domain.PayoutAccount;
import com.homa.provider.domain.PersonId;
import com.homa.provider.domain.Provider;
import com.homa.provider.domain.ProviderId;
import com.homa.provider.domain.SignInProvider;
import com.homa.provider.domain.SignInSubject;
import com.homa.provider.usecase.port.out.ProviderRepository;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Providers, their team and their payout account in Postgres. */
public final class JdbcProviders implements ProviderRepository {

    private final JdbcClient jdbc;

    public JdbcProviders(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Provider> findById(ProviderId id) {
        return jdbc.sql("SELECT * FROM provider WHERE id = :id")
                .param("id", id.value())
                .query((rs, row) -> provider(rs))
                .optional();
    }

    @Override
    public Optional<Provider> findBySignInSubject(SignInSubject subject) {
        return jdbc.sql("SELECT * FROM provider WHERE sign_in_provider = :provider AND sign_in_subject = :subject")
                .param("provider", subject.provider().name())
                .param("subject", subject.subject())
                .query((rs, row) -> provider(rs))
                .optional();
    }

    @Override
    public boolean isOnAnOpenTeam(PersonId person) {
        return jdbc.sql("""
                        SELECT EXISTS (
                            SELECT 1 FROM provider p
                            WHERE NOT p.closed
                              AND (p.person_id = :person
                                   OR EXISTS (SELECT 1 FROM provider_helper h
                                              WHERE h.provider_id = p.id AND h.person_id = :person
                                                AND h.status <> 'REMOVED')))""")
                .param("person", person.value())
                .query(Boolean.class)
                .single();
    }

    @Override
    public List<Provider> findAllById(Collection<ProviderId> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return jdbc.sql("SELECT * FROM provider WHERE id IN (:ids)")
                .param("ids", ids.stream().map(ProviderId::value).toList())
                .query((rs, row) -> provider(rs))
                .list();
    }

    @Override
    public void save(Provider provider) {
        PayoutAccount account = provider.payoutAccount().orElse(null);
        jdbc.sql("""
                        INSERT INTO provider (id, name, person_id, sign_in_provider, sign_in_subject,
                                              payout_account_reference, payout_account_verified, closed, suspended)
                        VALUES (:id, :name, :provider, :signInProvider, :signInSubject, :accountReference, :accountVerified,
                                :closed, :suspended)
                        ON CONFLICT (id) DO UPDATE SET
                            name = EXCLUDED.name,
                            payout_account_reference = EXCLUDED.payout_account_reference,
                            payout_account_verified = EXCLUDED.payout_account_verified,
                            closed = EXCLUDED.closed,
                            suspended = EXCLUDED.suspended""")
                .param("id", provider.id().value())
                .param("name", provider.name())
                .param("provider", provider.personId().value())
                .param("signInProvider", provider.signInSubject().provider().name())
                .param("signInSubject", provider.signInSubject().subject())
                .param("accountReference", account == null ? null : account.reference().value())
                .param("accountVerified", account == null ? null : account.verified())
                .param("closed", provider.closed())
                .param("suspended", provider.suspended())
                .update();
        jdbc.sql("DELETE FROM provider_helper WHERE provider_id = :id")
                .param("id", provider.id().value())
                .update();
        List<Helper> team = provider.helpers();
        for (int position = 0; position < team.size(); position++) {
            jdbc.sql("""
                            INSERT INTO provider_helper (provider_id, person_id, status, position)
                            VALUES (:provider, :person, :status, :position)""")
                    .param("provider", provider.id().value())
                    .param("person", team.get(position).personId().value())
                    .param("status", team.get(position).status().name())
                    .param("position", position)
                    .update();
        }
    }

    private Provider provider(ResultSet rs) throws SQLException {
        String id = rs.getString("id");
        String reference = rs.getString("payout_account_reference");
        List<Helper> team = jdbc.sql("SELECT person_id, status FROM provider_helper WHERE provider_id = :id ORDER BY position")
                .param("id", id)
                .query((row, n) -> new Helper(new PersonId(row.getString("person_id")), HelperStatus.valueOf(row.getString("status"))))
                .list();
        return Provider.restore(
                new ProviderId(id),
                rs.getString("name"),
                new PersonId(rs.getString("person_id")),
                new SignInSubject(SignInProvider.valueOf(rs.getString("sign_in_provider")), rs.getString("sign_in_subject")),
                team,
                reference == null ? null : new PayoutAccount(new AccountReference(reference), rs.getBoolean("payout_account_verified")),
                rs.getBoolean("closed"),
                rs.getBoolean("suspended"));
    }
}
