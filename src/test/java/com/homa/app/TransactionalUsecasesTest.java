package com.homa.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.shared.persistence.ConcurrentChange;
import com.homa.testsupport.PostgresTestDatabase;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

class TransactionalUsecasesTest {

    /** A usecase port with one call, and what it does is up to the test. */
    interface Withdrawer {
        String withdraw(String reservation);
    }

    private JdbcClient jdbc;
    private DataSourceTransactionManager transactions;
    private TransactionalUsecases usecases;
    private final List<String> attempts = new ArrayList<>();

    @BeforeEach
    void freshSchema() {
        DataSource dataSource = PostgresTestDatabase.freshMigratedSchema();
        jdbc = JdbcClient.create(dataSource);
        transactions = new DataSourceTransactionManager(dataSource);
        usecases = new TransactionalUsecases(transactions);
    }

    private Withdrawer losingTwice() {
        return reservation -> {
            attempts.add("in a transaction: " + TransactionSynchronizationManager.isActualTransactionActive());
            jdbc.sql("INSERT INTO processed_message (event_id, consumer, processed_at) VALUES (:id, 'test', now())")
                    .param("id", "attempt-" + attempts.size())
                    .update();
            if (attempts.size() < 3) {
                throw new ConcurrentChange("Aisyah's withdrawal lost to Kemas Home's acceptance");
            }
            return reservation + " is withdrawn";
        };
    }

    @Test
    void aUsecaseRunsInATransactionAndCommitsWhenItReturns() {
        Withdrawer withdrawer = usecases.wrap(Withdrawer.class, reservation -> {
            jdbc.sql("INSERT INTO processed_message (event_id, consumer, processed_at) VALUES ('e', 'test', now())")
                    .update();
            return "ok";
        });

        withdrawer.withdraw("r-1");

        assertThat(jdbc.sql("SELECT count(*) FROM processed_message").query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    void aUsecaseThatThrowsLeavesNothingBehind() {
        Withdrawer withdrawer = usecases.wrap(Withdrawer.class, reservation -> {
            jdbc.sql("INSERT INTO processed_message (event_id, consumer, processed_at) VALUES ('e', 'test', now())")
                    .update();
            throw new IllegalStateException("a rule was broken");
        });

        assertThatThrownBy(() -> withdrawer.withdraw("r-1")).isInstanceOf(IllegalStateException.class);

        assertThat(jdbc.sql("SELECT count(*) FROM processed_message").query(Integer.class).single()).isZero();
        assertThat(attempts).isEmpty();
    }

    @Test
    @Tag("CHANGE-3")
    void aCallThatLosesToAnotherChangeStartsAgainInANewTransactionAndOnlyTheLastAttemptIsKept() {
        Withdrawer withdrawer = usecases.wrap(Withdrawer.class, losingTwice());

        String result = withdrawer.withdraw("r-1");

        assertThat(result).isEqualTo("r-1 is withdrawn");
        assertThat(attempts).containsExactly(
                "in a transaction: true", "in a transaction: true", "in a transaction: true");
        assertThat(jdbc.sql("SELECT event_id FROM processed_message").query(String.class).list())
                .containsExactly("attempt-3");
    }

    @Test
    @Tag("CHANGE-3")
    void aCallThatKeepsLosingGivesUpAndKeepsNothing() {
        Withdrawer withdrawer = usecases.wrap(Withdrawer.class, reservation -> {
            attempts.add(reservation);
            jdbc.sql("INSERT INTO processed_message (event_id, consumer, processed_at) VALUES ('e', 'test', now())")
                    .update();
            throw new ConcurrentChange("always second");
        });

        assertThatThrownBy(() -> withdrawer.withdraw("r-1")).isInstanceOf(ConcurrentChange.class);

        assertThat(attempts).hasSize(4);
        assertThat(jdbc.sql("SELECT count(*) FROM processed_message").query(Integer.class).single()).isZero();
    }

    @Test
    @Tag("CHANGE-3")
    void aCallMadeInsideAnOpenTransactionJoinsItAndTheCallerStartsOverInstead() {
        Withdrawer withdrawer = usecases.wrap(Withdrawer.class, losingTwice());

        assertThatThrownBy(() -> new TransactionTemplate(transactions).executeWithoutResult(status -> withdrawer.withdraw("r-1")))
                .isInstanceOf(ConcurrentChange.class);

        assertThat(attempts).hasSize(1);
    }
}
