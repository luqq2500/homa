package com.homa.chat.infra.persistent;

import com.homa.chat.domain.CustomerId;
import com.homa.chat.usecase.port.out.CustomerDirectory;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The customers Chat knows, in Postgres. The newest announcement replaces the last. */
public final class JdbcCustomerDirectory implements CustomerDirectory {

    private final JdbcClient jdbc;

    public JdbcCustomerDirectory(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<CustomerId> findByAccount(String account) {
        return jdbc.sql("SELECT customer_id FROM chat_customer WHERE account = :account")
                .param("account", account)
                .query(String.class)
                .optional()
                .map(CustomerId::new);
    }

    @Override
    public void forget(CustomerId id) {
        jdbc.sql("DELETE FROM chat_customer WHERE customer_id = :id").param("id", id.value()).update();
    }

    @Override
    public void save(CustomerId id, String account) {
        jdbc.sql("""
                        INSERT INTO chat_customer (customer_id, account) VALUES (:id, :account)
                        ON CONFLICT (customer_id) DO UPDATE SET account = EXCLUDED.account""")
                .param("id", id.value())
                .param("account", account)
                .update();
    }
}
