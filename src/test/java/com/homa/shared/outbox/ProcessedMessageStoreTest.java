package com.homa.shared.outbox;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.testsupport.PostgresTestDatabase;
import com.homa.testsupport.SettableClock;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class ProcessedMessageStoreTest {

    private ProcessedMessageStore store;
    private TransactionTemplate transaction;

    @BeforeEach
    void freshSchema() {
        DataSource dataSource = PostgresTestDatabase.freshMigratedSchema();
        store = new ProcessedMessageStore(JdbcClient.create(dataSource), SettableClock.atStart());
        transaction = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
    }

    @Test
    void anEventIsNewTheFirstTimeAConsumerSeesItAndAReplayAfterThat() {
        assertThat(store.firstTime("event-1", "chat")).isTrue();
        assertThat(store.firstTime("event-1", "chat")).isFalse();
        assertThat(store.firstTime("event-1", "chat")).isFalse();
    }

    @Test
    void eachConsumerSeesTheSameEventForTheFirstTimeItself() {
        assertThat(store.firstTime("event-1", "chat")).isTrue();
        assertThat(store.firstTime("event-1", "support")).isTrue();
    }

    @Test
    void eachEventIsNewToTheSameConsumer() {
        assertThat(store.firstTime("event-1", "chat")).isTrue();
        assertThat(store.firstTime("event-2", "chat")).isTrue();
    }

    @Test
    void aRolledBackTransactionForgetsTheEventSoTheReplayHandlesItForTheFirstTime() {
        Boolean insideRolledBack = transaction.execute(status -> {
            boolean first = store.firstTime("event-1", "chat");
            status.setRollbackOnly();
            return first;
        });

        assertThat(insideRolledBack).isTrue();
        assertThat(store.firstTime("event-1", "chat")).isTrue();
    }
}
