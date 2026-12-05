package com.homa.reservation.usecase;

import com.homa.reservation.domain.CustomerId;
import com.homa.reservation.domain.CustomerProfile;
import com.homa.reservation.usecase.port.out.CustomerProfileRepository;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Customer profiles kept in memory. */
final class InMemoryCustomerProfiles implements CustomerProfileRepository {

    private final Map<CustomerId, CustomerProfile> stored = new HashMap<>();

    @Override
    public Optional<CustomerProfile> findByAccount(String account) {
        return stored.values().stream().filter(profile -> profile.account().equals(account)).findFirst();
    }

    @Override
    public Optional<CustomerProfile> find(CustomerId customerId) {
        return Optional.ofNullable(stored.get(customerId));
    }

    @Override
    public void save(CustomerProfile profile) {
        stored.put(profile.id(), profile);
    }

    @Override
    public void delete(CustomerId customerId) {
        stored.remove(customerId);
    }

    void forget(CustomerId customerId) {
        stored.remove(customerId);
    }
}
