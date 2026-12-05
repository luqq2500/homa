package com.homa.customer.infra.persistent;

import com.homa.customer.domain.HomeAddress;
import com.homa.customer.domain.Customer;
import com.homa.customer.domain.CustomerId;
import com.homa.customer.domain.PhotoRef;
import com.homa.customer.domain.TermsAgreement;
import com.homa.customer.usecase.port.out.CustomerRepository;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Customers in Postgres, one row for each Google or Apple account. */
public final class JdbcCustomers implements CustomerRepository {

    private final JdbcClient jdbc;

    public JdbcCustomers(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Customer> findByAccount(String account) {
        return jdbc.sql("SELECT * FROM customer WHERE account = :account")
                .param("account", account)
                .query((rs, row) -> customer(rs))
                .optional();
    }

    @Override
    public Optional<Customer> findById(CustomerId id) {
        return jdbc.sql("SELECT * FROM customer WHERE id = :id")
                .param("id", id.value())
                .query((rs, row) -> customer(rs))
                .optional();
    }

    @Override
    public void delete(CustomerId id) {
        jdbc.sql("DELETE FROM customer WHERE id = :id").param("id", id.value()).update();
    }

    @Override
    public void save(Customer customer) {
        jdbc.sql("""
                        INSERT INTO customer (id, account, name, address, city, arrival_note, photo_key,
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
                .param("id", customer.id().value())
                .param("account", customer.account())
                .param("name", customer.name())
                .param("address", customer.address().address())
                .param("city", customer.address().city())
                .param("arrivalNote", customer.address().arrivalNote())
                .param("photo", customer.photo().map(PhotoRef::key).orElse(null))
                .param("termsVersion", customer.terms().version())
                .param("termsAgreedAt", OffsetDateTime.ofInstant(customer.terms().agreedAt(), ZoneOffset.UTC))
                .update();
    }

    private static Customer customer(ResultSet rs) throws SQLException {
        String photo = rs.getString("photo_key");
        Instant agreedAt = rs.getObject("terms_agreed_at", OffsetDateTime.class).toInstant();
        return Customer.register(
                new CustomerId(rs.getString("id")),
                rs.getString("account"),
                rs.getString("name"),
                new HomeAddress(rs.getString("address"), rs.getString("city"), rs.getString("arrival_note")),
                photo == null ? null : new PhotoRef(photo),
                new TermsAgreement(rs.getString("terms_version"), agreedAt));
    }
}
