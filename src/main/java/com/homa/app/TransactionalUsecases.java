package com.homa.app;

import org.springframework.aop.framework.ProxyFactory;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.interceptor.MatchAlwaysTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

/**
 * A usecase cannot open a transaction itself: the usecase layer knows no framework. Its {@code port/in} bean is
 * wrapped here instead, so one call to the port is one transaction. It commits when the call returns and rolls back
 * when it throws, and an event published through the outbox is written in that same transaction.
 */
final class TransactionalUsecases {

    private final TransactionInterceptor transaction;

    TransactionalUsecases(PlatformTransactionManager transactions) {
        this.transaction = new TransactionInterceptor(transactions, new MatchAlwaysTransactionAttributeSource());
    }

    <T> T wrap(Class<T> port, T usecase) {
        ProxyFactory factory = new ProxyFactory(usecase);
        factory.setInterfaces(port);
        factory.addAdvice(transaction);
        return port.cast(factory.getProxy());
    }
}
