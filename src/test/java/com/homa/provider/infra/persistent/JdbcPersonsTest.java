package com.homa.provider.infra.persistent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.provider.domain.CheckBuilder;
import com.homa.provider.domain.IdentityNumber;
import com.homa.provider.domain.IdentityNumberView;
import com.homa.provider.domain.Person;
import com.homa.provider.domain.PersonId;
import com.homa.provider.domain.PhotoRef;
import com.homa.provider.domain.SupportAgent;
import java.time.Instant;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

class JdbcPersonsTest {

    private final ProviderDatabase db = new ProviderDatabase();

    @Test
    @Tag("SETUP-5")
    void everyRepositoryRoundTripsItsAggregate() {
        Person azman = db.savedAzman();

        Person found = db.persons.findById(azman.id()).orElseThrow();

        assertThat(found.id()).isEqualTo(azman.id());
        assertThat(found.name()).isEqualTo("Azman");
        assertThat(found.identityNumber()).isEqualTo(new IdentityNumber("800101141234"));
        assertThat(found.photo()).isEqualTo(new PhotoRef("photos/azman-1"));
        assertThat(found.pendingPhoto()).isEmpty();
        assertThat(found.verifiedAt()).isEqualTo(CheckBuilder.NOW);
        assertThat(found.privacyNoticeAgreedAt()).isEqualTo(CheckBuilder.NOW);
        assertThat(found.numberViews()).isEmpty();
    }

    @Test
    @Tag("SETUP-5")
    void aPersonIsStoredWithOnlyTheirNamePhotoResultAndNumber() {
        assertThat(db.jdbc.sql("""
                        SELECT column_name FROM information_schema.columns
                        WHERE table_name = 'person' AND (column_name LIKE '%image%' OR column_name LIKE '%document%')""")
                        .query(String.class)
                        .list())
                .isEmpty();
    }

    @Test
    @Tag("SETUP-6")
    void theIdentityNumberIsNotInTheDatabaseInTheClear() {
        Person azman = db.savedAzman();

        String stored = db.jdbc
                .sql("SELECT identity_number_encrypted || identity_number_hash || name FROM person WHERE id = :id")
                .param("id", azman.id().value())
                .query(String.class)
                .single();

        assertThat(stored).doesNotContain("800101141234").doesNotContain("800101-14-1234");
    }

    @Test
    @Tag("SETUP-6")
    void aPersonIsRecognisedByTheirNumber() {
        Person azman = db.savedAzman();
        db.persons.save(CheckBuilder.siti().verifiedPerson());

        assertThat(db.persons.findByIdentityNumber(new IdentityNumber("800101-14-1234")))
                .get()
                .extracting(Person::id)
                .isEqualTo(azman.id());
        assertThat(db.persons.findByIdentityNumber(new IdentityNumber("111111111111"))).isEmpty();
    }

    @Test
    @Tag("SETUP-6")
    void twoPeopleCannotHoldTheSameNumber() {
        db.savedAzman();
        Person other = Person.verify(PersonId.generate(), CheckBuilder.azman().named("Another").build(), CheckBuilder.TODAY);

        assertThatThrownBy(() -> db.persons.save(other)).isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    @Tag("SETUP-4")
    void aPendingPhotoIsKeptUntilItIsApprovedOrRejected() {
        Person azman = db.savedAzman();
        azman.proposePhoto(new PhotoRef("photos/azman-2"));
        db.persons.save(azman);

        Person waiting = db.persons.findById(azman.id()).orElseThrow();
        assertThat(waiting.photo()).isEqualTo(new PhotoRef("photos/azman-1"));
        assertThat(waiting.pendingPhoto()).contains(new PhotoRef("photos/azman-2"));

        waiting.approvePendingPhoto();
        db.persons.save(waiting);

        Person approved = db.persons.findById(azman.id()).orElseThrow();
        assertThat(approved.photo()).isEqualTo(new PhotoRef("photos/azman-2"));
        assertThat(approved.pendingPhoto()).isEmpty();
    }

    @Test
    @Tag("SETUP-6")
    void everyViewOfTheNumberIsKeptInOrderAndNeverLost() {
        Person siti = CheckBuilder.siti().verifiedPerson();
        db.persons.save(siti);
        Instant first = Instant.parse("2026-12-06T03:00:00Z");
        Instant second = Instant.parse("2026-12-07T03:00:00Z");

        Person loaded = db.persons.findById(siti.id()).orElseThrow();
        loaded.revealNumberTo(new SupportAgent("agent-7"), first);
        db.persons.save(loaded);
        Person again = db.persons.findById(siti.id()).orElseThrow();
        again.revealNumberTo(new SupportAgent("agent-9"), second);
        db.persons.save(again);

        assertThat(db.persons.findById(siti.id()).orElseThrow().numberViews())
                .containsExactly(
                        new IdentityNumberView(new SupportAgent("agent-7"), first),
                        new IdentityNumberView(new SupportAgent("agent-9"), second));
    }

    @Test
    void aPersonVerifiedAgainKeepsTheirRecordOfViews() {
        Person siti = CheckBuilder.siti().verifiedPerson();
        siti.revealNumberTo(new SupportAgent("agent-7"), CheckBuilder.NOW);
        db.persons.save(siti);

        Person loaded = db.persons.findById(siti.id()).orElseThrow();
        loaded.verifyAgain(CheckBuilder.siti().named("Siti Binti").build(), CheckBuilder.TODAY);
        db.persons.save(loaded);

        Person found = db.persons.findById(siti.id()).orElseThrow();
        assertThat(found.name()).isEqualTo("Siti Binti");
        assertThat(found.numberViews()).hasSize(1);
    }

    @Test
    void aPersonWhoIsNotSavedIsNotFound() {
        assertThat(db.persons.findById(PersonId.generate())).isEmpty();
    }

    @Test
    void aPersonWhoLeftIsFoundByWhenTheyLeftUntilTheyArePurged() {
        Person siti = CheckBuilder.siti().verifiedPerson();
        Instant left = Instant.parse("2026-12-07T12:00:00Z");
        siti.leaves(left);
        db.persons.save(siti);

        assertThat(db.persons.findLeftBy(left.minusSeconds(1))).isEmpty();
        assertThat(db.persons.findLeftBy(left)).extracting(Person::id).containsExactly(siti.id());
        assertThat(db.persons.findById(siti.id()).orElseThrow().leftAt()).contains(left);

        siti.purge(Instant.parse("2027-12-07T12:00:00Z"));
        db.persons.save(siti);

        assertThat(db.persons.findLeftBy(left)).isEmpty();
    }

    @Test
    void aPurgedPersonKeepsNoNameNumberOrPhotoAndTheirNumberCanBeUsedAgain() {
        Person siti = CheckBuilder.siti().verifiedPerson();
        db.persons.save(siti);
        siti.leaves(Instant.parse("2026-12-07T12:00:00Z"));
        siti.purge(Instant.parse("2027-12-07T12:00:00Z"));

        db.persons.save(siti);

        Person found = db.persons.findById(siti.id()).orElseThrow();
        assertThat(found.isPurged()).isTrue();
        assertThat(found.name()).isEqualTo(Person.REMOVED);
        assertThat(found.identityNumber()).isEqualTo(IdentityNumber.REMOVED);
        assertThat(found.photo()).isEqualTo(new PhotoRef(Person.REMOVED));
        assertThat(db.jdbc.sql("SELECT identity_number_encrypted FROM person WHERE id = :id")
                        .param("id", siti.id().value())
                        .query(String.class)
                        .single())
                .isEmpty();
        assertThat(db.persons.findByIdentityNumber(new IdentityNumber("990909101111"))).isEmpty();
        Person comesBack = CheckBuilder.siti().verifiedPerson();
        db.persons.save(comesBack);
        assertThat(db.persons.findById(comesBack.id())).isPresent();
    }

    @Test
    void aPurgedPersonsRecordOfViewsStays() {
        Person siti = CheckBuilder.siti().verifiedPerson();
        siti.revealNumberTo(new SupportAgent("agent-1"), Instant.parse("2026-12-01T00:00:00Z"));
        db.persons.save(siti);
        siti.leaves(Instant.parse("2026-12-07T12:00:00Z"));
        siti.purge(Instant.parse("2027-12-07T12:00:00Z"));

        db.persons.save(siti);

        assertThat(db.persons.findById(siti.id()).orElseThrow().numberViews()).hasSize(1);
    }
}
