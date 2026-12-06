package com.homa.customer.usecase;

import com.homa.customer.domain.Customer;
import com.homa.customer.usecase.dto.CustomerRegistrationRequest;
import com.homa.customer.usecase.dto.CustomerRegistrationResponse;
import com.homa.customer.usecase.exception.CustomerAlreadyRegistered;
import com.homa.customer.usecase.port.in.CustomerRegistrator;
import com.homa.customer.usecase.port.out.CustomerRepository;
import com.homa.customer.usecase.port.out.OneTimeCodes;
import java.util.UUID;

public final class RegisterCustomer implements CustomerRegistrator {

    private final CustomerRepository customers;
    private final OneTimeCodes codes;
    private final ProfileChanges profileChanges;

    public RegisterCustomer(CustomerRepository customers, OneTimeCodes codes, ProfileChanges profileChanges) {
        this.customers = customers;
        this.codes = codes;
        this.profileChanges = profileChanges;
    }

    @Override
    public CustomerRegistrationResponse register(CustomerRegistrationRequest request) {
        if (customers.findBySubject(request.subject()).isPresent()) {
            throw new CustomerAlreadyRegistered("This sign-in already holds a customer account");
        }
        Customer customer = Customer.register(UUID.randomUUID().toString(), request.subject(), request.name(), request.photoReference(), request.phone(),
                request.address(), request.city(), request.arrivalNote(), request.termsVersion());
        customers.save(customer);
        codes.send(request.phone());
        profileChanges.publish(customer);
        return new CustomerRegistrationResponse(customer.id());
    }
}
