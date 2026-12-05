package com.homa.customer.usecase;

import com.homa.customer.domain.Customer;
import com.homa.customer.usecase.port.out.CustomerRepository;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Customers kept in memory, keyed by account. */
final class InMemoryCustomers implements CustomerRepository {

    private final Map<String, Customer> stored = new LinkedHashMap<>();

    @Override
    public Optional<Customer> findByAccount(String account) {
        return Optional.ofNullable(stored.get(account));
    }

    @Override
    public void save(Customer customer) {
        stored.put(customer.account(), customer);
    }

    int count() {
        return stored.size();
    }
}
