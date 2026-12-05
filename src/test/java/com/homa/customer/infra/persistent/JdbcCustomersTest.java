package com.homa.customer.infra.persistent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.customer.domain.HomeAddress;
import com.homa.customer.domain.Customer;
import com.homa.customer.domain.CustomerId;
import com.homa.customer.domain.PhotoRef;
import com.homa.customer.domain.TermsAgreement;
import com.homa.testsupport.PostgresTestDatabase;
import java.time.Instant;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;

class JdbcCustomersTest {

    private static final Instant AT = Instant.parse("2026-12-07T12:00:00Z");

    private final JdbcClient jdbc = JdbcClient.create(PostgresTestDatabase.freshMigratedSchema());
    private final JdbcCustomers customers = new JdbcCustomers(jdbc);

    private static Customer aisyah(String account, PhotoRef photo) {
        return Customer.register(
                CustomerId.generate(),
                account,
                "Aisyah",
                new HomeAddress("12 Jalan Salak 3", "Salak Tinggi", "Guardhouse: say unit B-12-3"),
                photo,
                new TermsAgreement("2026-12", AT));
    }

    @Test
    @Tag("RES-1")
    void everyRepositoryRoundTripsItsAggregate() {
        Customer aisyah = aisyah("GOOGLE:1234", new PhotoRef("photos/aisyah"));
        customers.save(aisyah);

        Customer found = customers.findByAccount("GOOGLE:1234").orElseThrow();

        assertThat(found.id()).isEqualTo(aisyah.id());
        assertThat(found.name()).isEqualTo("Aisyah");
        assertThat(found.address()).isEqualTo(new HomeAddress("12 Jalan Salak 3", "Salak Tinggi", "Guardhouse: say unit B-12-3"));
        assertThat(found.photo()).contains(new PhotoRef("photos/aisyah"));
        assertThat(found.terms()).isEqualTo(new TermsAgreement("2026-12", AT));
    }

    @Test
    @Tag("RES-1")
    void aCustomerWithoutAPhotoComesBackWithoutOne() {
        customers.save(aisyah("GOOGLE:1234", null));

        assertThat(customers.findByAccount("GOOGLE:1234").orElseThrow().photo()).isEmpty();
    }

    @Test
    @Tag("RES-2")
    void anAccountWithNoCustomerFindsNone() {
        customers.save(aisyah("GOOGLE:1234", null));

        assertThat(customers.findByAccount("GOOGLE:9999")).isEmpty();
        assertThat(customers.findByAccount("APPLE:1234")).isEmpty();
    }

    @Test
    @Tag("RES-2")
    void theDatabaseHoldsOneCustomerForEachAccountEvenWhenTwoRegisterAtOnce() {
        customers.save(aisyah("GOOGLE:1234", null));

        assertThatThrownBy(() -> customers.save(aisyah("GOOGLE:1234", null))).isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    @Tag("RES-1")
    void savingTheSameCustomerAgainChangesTheirProfileInsteadOfAddingOne() {
        Customer aisyah = aisyah("GOOGLE:1234", null);
        customers.save(aisyah);

        customers.save(Customer.register(
                aisyah.id(),
                "GOOGLE:1234",
                "Aisyah binti Hassan",
                new HomeAddress("5 Jalan Cempaka", "Cyberjaya", "Gate code 4321"),
                new PhotoRef("photos/new"),
                new TermsAgreement("2027-01", AT.plusSeconds(60))));

        Customer found = customers.findByAccount("GOOGLE:1234").orElseThrow();
        assertThat(jdbc.sql("SELECT count(*) FROM customer").query(Integer.class).single()).isEqualTo(1);
        assertThat(found.name()).isEqualTo("Aisyah binti Hassan");
        assertThat(found.address().city()).isEqualTo("Cyberjaya");
        assertThat(found.address().arrivalNote()).isEqualTo("Gate code 4321");
        assertThat(found.photo()).contains(new PhotoRef("photos/new"));
        assertThat(found.terms()).isEqualTo(new TermsAgreement("2027-01", AT.plusSeconds(60)));
    }

    @Test
    void aCustomerIsFoundByTheirIdAndForgottenWhenDeleted() {
        Customer aisyah = aisyah("GOOGLE:1234", null);
        Customer mei = aisyah("GOOGLE:5678", null);
        customers.save(aisyah);
        customers.save(mei);

        assertThat(customers.findById(aisyah.id())).map(Customer::account).contains("GOOGLE:1234");
        assertThat(customers.findById(CustomerId.generate())).isEmpty();

        customers.delete(aisyah.id());

        assertThat(customers.findById(aisyah.id())).isEmpty();
        assertThat(customers.findByAccount("GOOGLE:1234")).isEmpty();
        assertThat(customers.findByAccount("GOOGLE:5678")).isPresent();
    }
}
