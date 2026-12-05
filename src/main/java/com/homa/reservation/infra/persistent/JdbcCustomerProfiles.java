package com.homa.reservation.infra.persistent;

import com.homa.reservation.domain.CustomerId;
import com.homa.reservation.domain.CustomerProfile;
import com.homa.reservation.domain.HomeAddress;
import com.homa.reservation.usecase.port.out.CustomerProfileRepository;
import com.homa.shared.persistence.Rows;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;

/** What Reservation knows of each customer, in Postgres. The newest announcement replaces the last. */
public final class JdbcCustomerProfiles implements CustomerProfileRepository {

    private final JdbcClient jdbc;

    public JdbcCustomerProfiles(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<CustomerProfile> findByAccount(String account) {
        return jdbc.sql("SELECT * FROM customer_profile WHERE account = :account")
                .param("account", account)
                .query((rs, row) -> profile(rs))
                .optional();
    }

    @Override
    public Optional<CustomerProfile> find(CustomerId customerId) {
        return jdbc.sql("SELECT * FROM customer_profile WHERE customer_id = :id")
                .param("id", customerId.value())
                .query((rs, row) -> profile(rs))
                .optional();
    }

    @Override
    public void save(CustomerProfile profile) {
        jdbc.sql("""
                        INSERT INTO customer_profile (customer_id, account, address, city, arrival_note, as_of)
                        VALUES (:id, :account, :address, :city, :arrivalNote, :asOf)
                        ON CONFLICT (customer_id) DO UPDATE SET
                            account = EXCLUDED.account, address = EXCLUDED.address, city = EXCLUDED.city,
                            arrival_note = EXCLUDED.arrival_note, as_of = EXCLUDED.as_of""")
                .param("id", profile.id().value())
                .param("account", profile.account())
                .param("address", profile.address().address())
                .param("city", profile.address().city())
                .param("arrivalNote", profile.address().arrivalNote())
                .param("asOf", Rows.utc(profile.asOf()))
                .update();
    }

    @Override
    public void delete(CustomerId customerId) {
        jdbc.sql("DELETE FROM customer_profile WHERE customer_id = :id").param("id", customerId.value()).update();
    }

    private static CustomerProfile profile(ResultSet rs) throws SQLException {
        return new CustomerProfile(
                new CustomerId(rs.getString("customer_id")),
                rs.getString("account"),
                new HomeAddress(rs.getString("address"), rs.getString("city"), rs.getString("arrival_note")),
                Rows.instant(rs, "as_of"));
    }
}
