package com.homa.customer.usecase.port.out;

import com.homa.customer.domain.Customer;
import java.util.Optional;

public interface CustomerRepository {

    Optional<Customer> findByAccount(String account);

    void save(Customer customer);
}
