package com.homa.provider.infra.persistent;

import com.homa.provider.domain.IdentityNumber;
import com.homa.provider.domain.IdentityNumberView;
import com.homa.provider.domain.Person;
import com.homa.provider.domain.PersonId;
import com.homa.provider.domain.PhotoRef;
import com.homa.provider.domain.SupportAgent;
import com.homa.provider.usecase.port.out.PersonRepository;
import com.homa.shared.persistence.Rows;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;

/** People in Postgres. The identity number is stored encrypted, with a hash to recognise it by. */
public final class JdbcPersons implements PersonRepository {

    private final JdbcClient jdbc;
    private final SecretBox secrets;

    public JdbcPersons(JdbcClient jdbc, SecretBox secrets) {
        this.jdbc = jdbc;
        this.secrets = secrets;
    }

    @Override
    public Optional<Person> findById(PersonId id) {
        return jdbc.sql("SELECT * FROM person WHERE id = :id")
                .param("id", id.value())
                .query((rs, row) -> person(rs))
                .optional();
    }

    @Override
    public Optional<Person> findByIdentityNumber(IdentityNumber number) {
        return jdbc.sql("SELECT * FROM person WHERE identity_number_hash = :hash")
                .param("hash", secrets.lookupHash(number.digits()))
                .query((rs, row) -> person(rs))
                .optional();
    }

    @Override
    public List<Person> findLeftBy(Instant before) {
        return jdbc.sql("SELECT * FROM person WHERE left_at <= :before AND purged_at IS NULL ORDER BY left_at, id")
                .param("before", Rows.utc(before))
                .query((rs, row) -> person(rs))
                .list();
    }

    @Override
    public void save(Person person) {
        if (person.isPurged()) {
            purge(person);
            return;
        }
        jdbc.sql("""
                        INSERT INTO person (id, name, identity_number_encrypted, identity_number_hash, verified_at,
                                            privacy_notice_agreed_at, photo_key, pending_photo_key, left_at)
                        VALUES (:id, :name, :encrypted, :hash, :verifiedAt, :agreedAt, :photo, :pending, :leftAt)
                        ON CONFLICT (id) DO UPDATE SET
                            name = EXCLUDED.name,
                            verified_at = EXCLUDED.verified_at,
                            privacy_notice_agreed_at = EXCLUDED.privacy_notice_agreed_at,
                            photo_key = EXCLUDED.photo_key,
                            pending_photo_key = EXCLUDED.pending_photo_key,
                            left_at = EXCLUDED.left_at""")
                .param("id", person.id().value())
                .param("name", person.name())
                .param("encrypted", secrets.encrypt(person.identityNumber().digits()))
                .param("hash", secrets.lookupHash(person.identityNumber().digits()))
                .param("verifiedAt", Rows.utc(person.verifiedAt()))
                .param("agreedAt", Rows.utc(person.privacyNoticeAgreedAt()))
                .param("photo", person.photo().key())
                .param("pending", person.pendingPhoto().map(PhotoRef::key).orElse(null))
                .param("leftAt", Rows.utc(person.leftAt().orElse(null)))
                .update();
        // The record of views only grows, so a view already stored at its position is left as it is.
        List<IdentityNumberView> views = person.numberViews();
        for (int position = 0; position < views.size(); position++) {
            jdbc.sql("""
                            INSERT INTO person_number_view (person_id, position, agent_id, viewed_at)
                            VALUES (:person, :position, :agent, :at)
                            ON CONFLICT (person_id, position) DO NOTHING""")
                    .param("person", person.id().value())
                    .param("position", position)
                    .param("agent", views.get(position).agent().id())
                    .param("at", Rows.utc(views.get(position).at()))
                    .update();
        }
    }

    /** A purged person keeps no number, name or photo. Their hash is made unique by their ID, as the column must be. */
    private void purge(Person person) {
        jdbc.sql("""
                        UPDATE person SET name = :name, identity_number_encrypted = '',
                                          identity_number_hash = 'purged:' || id, photo_key = :photo,
                                          pending_photo_key = NULL, left_at = :leftAt, purged_at = :purgedAt
                        WHERE id = :id""")
                .param("id", person.id().value())
                .param("name", person.name())
                .param("photo", person.photo().key())
                .param("leftAt", Rows.utc(person.leftAt().orElse(null)))
                .param("purgedAt", Rows.utc(person.purgedAt().orElse(null)))
                .update();
    }

    private Person person(java.sql.ResultSet rs) throws java.sql.SQLException {
        String id = rs.getString("id");
        String pending = rs.getString("pending_photo_key");
        List<IdentityNumberView> views = jdbc.sql(
                        "SELECT agent_id, viewed_at FROM person_number_view WHERE person_id = :id ORDER BY position")
                .param("id", id)
                .query((viewRow, n) ->
                        new IdentityNumberView(new SupportAgent(viewRow.getString("agent_id")), Rows.instant(viewRow, "viewed_at")))
                .list();
        return Person.restore(
                new PersonId(id),
                rs.getString("name"),
                rs.getTimestamp("purged_at") == null
                        ? new IdentityNumber(secrets.decrypt(rs.getString("identity_number_encrypted")))
                        : IdentityNumber.REMOVED,
                Rows.instant(rs, "verified_at"),
                Rows.instant(rs, "privacy_notice_agreed_at"),
                new PhotoRef(rs.getString("photo_key")),
                pending == null ? null : new PhotoRef(pending),
                views,
                Rows.instant(rs, "left_at"),
                Rows.instant(rs, "purged_at"));
    }
}
