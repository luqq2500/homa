package com.homa.homeowner.infra.persistent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.homeowner.domain.HomeAddress;
import com.homa.homeowner.domain.Homeowner;
import com.homa.homeowner.domain.HomeownerId;
import com.homa.homeowner.domain.PhotoRef;
import com.homa.homeowner.domain.TermsAgreement;
import com.homa.testsupport.PostgresTestDatabase;
import java.time.Instant;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;

class JdbcHomeownersTest {

    private static final Instant AT = Instant.parse("2026-12-07T12:00:00Z");

    private final JdbcClient jdbc = JdbcClient.create(PostgresTestDatabase.freshMigratedSchema());
    private final JdbcHomeowners homeowners = new JdbcHomeowners(jdbc);

    private static Homeowner aisyah(String account, PhotoRef photo) {
        return Homeowner.register(
                HomeownerId.generate(),
                account,
                "Aisyah",
                new HomeAddress("12 Jalan Salak 3", "Salak Tinggi", "Guardhouse: say unit B-12-3"),
                photo,
                new TermsAgreement("2026-12", AT));
    }

    @Test
    @Tag("RES-1")
    void aSavedHomeownerComesBackWithEverythingTheyRegisteredWith() {
        Homeowner aisyah = aisyah("GOOGLE:1234", new PhotoRef("photos/aisyah"));
        homeowners.save(aisyah);

        Homeowner found = homeowners.findByAccount("GOOGLE:1234").orElseThrow();

        assertThat(found.id()).isEqualTo(aisyah.id());
        assertThat(found.name()).isEqualTo("Aisyah");
        assertThat(found.address()).isEqualTo(new HomeAddress("12 Jalan Salak 3", "Salak Tinggi", "Guardhouse: say unit B-12-3"));
        assertThat(found.photo()).contains(new PhotoRef("photos/aisyah"));
        assertThat(found.terms()).isEqualTo(new TermsAgreement("2026-12", AT));
    }

    @Test
    @Tag("RES-1")
    void aHomeownerWithoutAPhotoComesBackWithoutOne() {
        homeowners.save(aisyah("GOOGLE:1234", null));

        assertThat(homeowners.findByAccount("GOOGLE:1234").orElseThrow().photo()).isEmpty();
    }

    @Test
    @Tag("RES-2")
    void anAccountWithNoHomeownerFindsNone() {
        homeowners.save(aisyah("GOOGLE:1234", null));

        assertThat(homeowners.findByAccount("GOOGLE:9999")).isEmpty();
        assertThat(homeowners.findByAccount("APPLE:1234")).isEmpty();
    }

    @Test
    @Tag("RES-2")
    void theDatabaseHoldsOneHomeownerForEachAccountEvenWhenTwoRegisterAtOnce() {
        homeowners.save(aisyah("GOOGLE:1234", null));

        assertThatThrownBy(() -> homeowners.save(aisyah("GOOGLE:1234", null))).isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    @Tag("RES-1")
    void savingTheSameHomeownerAgainChangesTheirProfileInsteadOfAddingOne() {
        Homeowner aisyah = aisyah("GOOGLE:1234", null);
        homeowners.save(aisyah);

        homeowners.save(Homeowner.register(
                aisyah.id(),
                "GOOGLE:1234",
                "Aisyah binti Hassan",
                new HomeAddress("5 Jalan Cempaka", "Cyberjaya", "Gate code 4321"),
                new PhotoRef("photos/new"),
                new TermsAgreement("2027-01", AT.plusSeconds(60))));

        Homeowner found = homeowners.findByAccount("GOOGLE:1234").orElseThrow();
        assertThat(jdbc.sql("SELECT count(*) FROM homeowner").query(Integer.class).single()).isEqualTo(1);
        assertThat(found.name()).isEqualTo("Aisyah binti Hassan");
        assertThat(found.address().city()).isEqualTo("Cyberjaya");
        assertThat(found.address().arrivalNote()).isEqualTo("Gate code 4321");
        assertThat(found.photo()).contains(new PhotoRef("photos/new"));
        assertThat(found.terms()).isEqualTo(new TermsAgreement("2027-01", AT.plusSeconds(60)));
    }
}
