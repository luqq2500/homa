package com.homa.payment.usecase;

import com.homa.payment.domain.CheckoutId;
import com.homa.payment.domain.Payment;
import com.homa.payment.usecase.port.out.PaymentRepository;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Payments kept in memory. What is stored and what is loaded are copies, as with a database, so only a save keeps a change. */
final class InMemoryPayments implements PaymentRepository {

    private final Map<CheckoutId, Payment> stored = new HashMap<>();

    @Override
    public Optional<Payment> find(CheckoutId checkoutId) {
        return Optional.ofNullable(stored.get(checkoutId)).map(InMemoryPayments::copy);
    }

    @Override
    public void save(Payment payment) {
        stored.put(payment.checkoutId(), copy(payment));
    }

    @Override
    public java.util.List<Payment> findOfCustomer(String account) {
        return stored.values().stream()
                .filter(payment -> payment.customerAccount().equals(account))
                .sorted(java.util.Comparator.comparing(payment -> payment.checkoutId().value()))
                .map(InMemoryPayments::copy)
                .toList();
    }

    int count() {
        return stored.size();
    }

    private static Payment copy(Payment payment) {
        return Payment.restore(
                payment.checkoutId(),
                payment.customerAccount(),
                payment.amount(),
                payment.status(),
                payment.confirmed(),
                payment.counted().orElse(null),
                payment.confirmedAt().orElse(null),
                payment.version());
    }
}
