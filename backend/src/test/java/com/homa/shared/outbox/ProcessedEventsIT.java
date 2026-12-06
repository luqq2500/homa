package com.homa.shared.outbox;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.testsupport.TestDatabase;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class ProcessedEventsIT {

    private ProcessedEvents processed;
    private TransactionTemplate transaction;

    @BeforeEach
    void startFromAnEmptyDatabase() {
        TestDatabase.empty();
        processed = new ProcessedEvents(JdbcClient.create(TestDatabase.dataSource()));
        transaction = new TransactionTemplate(new DataSourceTransactionManager(TestDatabase.dataSource()));
    }

    @Test
    void aHandlerSeesAnEventTheFirstTimeAndNeverAgain() {
        UUID event = UUID.randomUUID();

        assertThat(processed.firstTime("provider.reservationRequested", event)).isTrue();
        assertThat(processed.firstTime("provider.reservationRequested", event)).isFalse();
    }

    @Test
    void everyHandlerSeesAnEventOnce() {
        UUID event = UUID.randomUUID();

        assertThat(processed.firstTime("chat.reservationRequested", event)).isTrue();
        assertThat(processed.firstTime("provider.reservationRequested", event)).isTrue();
    }

    @Test
    void theMarkIsUndoneWithTheHandlersWorkWhenTheHandlerFails() {
        UUID event = UUID.randomUUID();

        transaction.executeWithoutResult(status -> {
            assertThat(processed.firstTime("provider.reservationRequested", event)).isTrue();
            status.setRollbackOnly();
        });

        assertThat(processed.firstTime("provider.reservationRequested", event)).isTrue();
    }
}
