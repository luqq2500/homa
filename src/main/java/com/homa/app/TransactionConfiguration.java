package com.homa.app;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

/** The one place every context's usecases get their transactions from. */
@Configuration
class TransactionConfiguration {

    @Bean
    TransactionalUsecases transactionalUsecases(PlatformTransactionManager transactions) {
        return new TransactionalUsecases(transactions);
    }
}
