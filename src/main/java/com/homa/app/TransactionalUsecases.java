package com.homa.app;

import com.homa.shared.persistence.Retrying;
import org.aopalliance.intercept.MethodInterceptor;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.aop.ProxyMethodInvocation;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.interceptor.MatchAlwaysTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * A usecase cannot open a transaction itself: the usecase layer knows no framework. Its {@code port/in} bean is
 * wrapped here instead, so one call to the port is one transaction. It commits when the call returns and rolls back
 * when it throws, and an event published through the outbox is written in that same transaction.
 *
 * <p>When the call loses to another change recorded first, it starts again in a new transaction, from what is stored
 * now (CHANGE-3, RES-13). A call made inside a transaction that is already open, such as an event handler, joins it and
 * is not retried here: the caller that opened the transaction starts that over.
 */
final class TransactionalUsecases {

    private final TransactionInterceptor transaction;

    TransactionalUsecases(PlatformTransactionManager transactions) {
        this.transaction = new TransactionInterceptor(transactions, new MatchAlwaysTransactionAttributeSource());
    }

    <T> T wrap(Class<T> port, T usecase) {
        ProxyFactory factory = new ProxyFactory(usecase);
        factory.setInterfaces(port);
        factory.addAdvice(retryingOnConcurrentChange());
        factory.addAdvice(transaction);
        return port.cast(factory.getProxy());
    }

    private static MethodInterceptor retryingOnConcurrentChange() {
        return invocation -> {
            if (TransactionSynchronizationManager.isActualTransactionActive()) {
                return invocation.proceed();
            }
            ProxyMethodInvocation proxied = (ProxyMethodInvocation) invocation;
            return Retrying.onConcurrentChange(() -> {
                try {
                    return proxied.invocableClone().proceed();
                } catch (RuntimeException | Error e) {
                    throw e;
                } catch (Throwable e) {
                    throw new IllegalStateException(e);
                }
            });
        };
    }
}
