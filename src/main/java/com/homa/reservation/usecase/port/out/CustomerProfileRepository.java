package com.homa.reservation.usecase.port.out;

import com.homa.reservation.domain.CustomerId;
import com.homa.reservation.domain.CustomerProfile;
import java.util.Optional;

public interface CustomerProfileRepository {

    Optional<CustomerProfile> findByAccount(String account);

    Optional<CustomerProfile> find(CustomerId customerId);

    void save(CustomerProfile profile);

    /** Forgets the customer's profile: their address and arrival note. */
    void delete(CustomerId customerId);
}
