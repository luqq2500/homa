package com.homa.homeowner.infra.persistent;

import com.homa.homeowner.domain.HomeAddress;
import com.homa.homeowner.domain.Homeowner;
import com.homa.homeowner.domain.HomeownerId;
import com.homa.homeowner.domain.PhotoRef;
import com.homa.homeowner.domain.TermsAgreement;
import com.homa.homeowner.usecase.port.out.HomeownerRepository;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Homeowners in Postgres, one row for each Google or Apple account. */
public final class JdbcHomeowners implements HomeownerRepository {

    private final JdbcClient jdbc;

    public JdbcHomeowners(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Homeowner> findByAccount(String account) {
        return jdbc.sql("SELECT * FROM homeowner WHERE account = :account")
                .param("account", account)
                .query((rs, row) -> homeowner(rs))
                .optional();
    }

    @Override
    public void save(Homeowner homeowner) {
        jdbc.sql("""
                        INSERT INTO homeowner (id, account, name, address, city, arrival_note, photo_key,
                                               terms_version, terms_agreed_at)
                        VALUES (:id, :account, :name, :address, :city, :arrivalNote, :photo, :termsVersion, :termsAgreedAt)
                        ON CONFLICT (id) DO UPDATE SET
                            name = EXCLUDED.name,
                            address = EXCLUDED.address,
                            city = EXCLUDED.city,
                            arrival_note = EXCLUDED.arrival_note,
                            photo_key = EXCLUDED.photo_key,
                            terms_version = EXCLUDED.terms_version,
                            terms_agreed_at = EXCLUDED.terms_agreed_at""")
                .param("id", homeowner.id().value())
                .param("account", homeowner.account())
                .param("name", homeowner.name())
                .param("address", homeowner.address().address())
                .param("city", homeowner.address().city())
                .param("arrivalNote", homeowner.address().arrivalNote())
                .param("photo", homeowner.photo().map(PhotoRef::key).orElse(null))
                .param("termsVersion", homeowner.terms().version())
                .param("termsAgreedAt", OffsetDateTime.ofInstant(homeowner.terms().agreedAt(), ZoneOffset.UTC))
                .update();
    }

    private static Homeowner homeowner(ResultSet rs) throws SQLException {
        String photo = rs.getString("photo_key");
        Instant agreedAt = rs.getObject("terms_agreed_at", OffsetDateTime.class).toInstant();
        return Homeowner.register(
                new HomeownerId(rs.getString("id")),
                rs.getString("account"),
                rs.getString("name"),
                new HomeAddress(rs.getString("address"), rs.getString("city"), rs.getString("arrival_note")),
                photo == null ? null : new PhotoRef(photo),
                new TermsAgreement(rs.getString("terms_version"), agreedAt));
    }
}
