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

    @Override
    public Optional<Customer> findById(com.homa.customer.domain.CustomerId id) {
        return stored.values().stream().filter(customer -> customer.id().equals(id)).findFirst();
    }

    @Override
    public void delete(com.homa.customer.domain.CustomerId id) {
        stored.values().removeIf(customer -> customer.id().equals(id));
    }

    int count() {
        return stored.size();
    }
}
