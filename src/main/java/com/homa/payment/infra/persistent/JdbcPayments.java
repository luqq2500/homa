package com.homa.payment.infra.persistent;

import com.homa.kernel.Money;
import com.homa.payment.domain.CheckoutId;
import com.homa.payment.domain.Payment;
import com.homa.payment.domain.PaymentReference;
import com.homa.payment.domain.PaymentStatus;
import com.homa.payment.usecase.port.out.PaymentRepository;
import com.homa.shared.persistence.Rows;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Payments in Postgres, one row for each checkout, and a row for every payment the provider confirmed. The row's version
 * says which change it is built on, so a save made on top of a payment that has changed since fails, and the first
 * confirmed payment counts (RES-13).
 */
public final class JdbcPayments implements PaymentRepository {

    private final JdbcClient jdbc;

    public JdbcPayments(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Payment> find(CheckoutId checkoutId) {
        return jdbc.sql("SELECT * FROM payment WHERE checkout_id = :id")
                .param("id", checkoutId.value())
                .query((rs, row) -> payment(rs))
                .optional();
    }

    @Override
    public List<Payment> findOfCustomer(String account) {
        return jdbc.sql("SELECT * FROM payment WHERE customer_account = :account ORDER BY checkout_id")
                .param("account", account)
                .query((rs, row) -> payment(rs))
                .list();
    }

    @Override
    public void save(Payment payment) {
        int changed = payment.version() == 0 ? insert(payment) : update(payment);
        Rows.requireOneRow(changed, "The payment of checkout " + payment.checkoutId().value());
        for (PaymentReference confirmed : payment.confirmed()) {
            jdbc.sql("""
                            INSERT INTO payment_confirmation (reference, checkout_id) VALUES (:reference, :checkout)
                            ON CONFLICT (reference) DO NOTHING""")
                    .param("reference", confirmed.value())
                    .param("checkout", payment.checkoutId().value())
                    .update();
        }
    }

    private int insert(Payment payment) {
        return jdbc.sql("""
                        INSERT INTO payment (checkout_id, customer_account, amount_sen, status, counted, confirmed_at,
                                             version)
                        VALUES (:id, :account, :amount, :status, :counted, :confirmedAt, 1)
                        ON CONFLICT (checkout_id) DO NOTHING""")
                .param("id", payment.checkoutId().value())
                .param("account", payment.customerAccount())
                .param("amount", payment.amount().sen())
                .param("status", payment.status().name())
                .param("counted", payment.counted().map(PaymentReference::value).orElse(null))
                .param("confirmedAt", Rows.utc(payment.confirmedAt().orElse(null)))
                .update();
    }

    private int update(Payment payment) {
        return jdbc.sql("""
                        UPDATE payment SET status = :status, counted = :counted, confirmed_at = :confirmedAt,
                                           version = version + 1
                        WHERE checkout_id = :id AND version = :version""")
                .param("id", payment.checkoutId().value())
                .param("status", payment.status().name())
                .param("counted", payment.counted().map(PaymentReference::value).orElse(null))
                .param("confirmedAt", Rows.utc(payment.confirmedAt().orElse(null)))
                .param("version", payment.version())
                .update();
    }

    private Payment payment(ResultSet rs) throws SQLException {
        String checkoutId = rs.getString("checkout_id");
        Set<PaymentReference> confirmed = new HashSet<>(jdbc.sql("SELECT reference FROM payment_confirmation WHERE checkout_id = :id")
                .param("id", checkoutId)
                .query((row, index) -> new PaymentReference(row.getString("reference")))
                .list());
        String counted = rs.getString("counted");
        return Payment.restore(
                new CheckoutId(checkoutId),
                rs.getString("customer_account"),
                Money.ofSen(rs.getLong("amount_sen")),
                PaymentStatus.valueOf(rs.getString("status")),
                confirmed,
                counted == null ? null : new PaymentReference(counted),
                Rows.instant(rs, "confirmed_at"),
                rs.getLong("version"));
    }
}
