package com.homa.customer.usecase.port.out;

import com.homa.customer.domain.Customer;
import com.homa.customer.domain.CustomerId;
import java.util.Optional;

public interface CustomerRepository {

    Optional<Customer> findByAccount(String account);

    Optional<Customer> findById(CustomerId id);

    /** Forgets the customer: their profile is gone. The account can register again as a new customer. */
    void delete(CustomerId id);

    void save(Customer customer);
}
