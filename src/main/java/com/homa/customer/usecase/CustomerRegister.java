package com.homa.customer.usecase;

import com.homa.customer.domain.HomeAddress;
import com.homa.customer.domain.Customer;
import com.homa.customer.domain.CustomerId;
import com.homa.customer.domain.PhotoRef;
import com.homa.customer.domain.TermsAgreement;
import com.homa.customer.usecase.dto.RegisterCustomerRequest;
import com.homa.customer.usecase.dto.RegisterCustomerResponse;
import com.homa.customer.usecase.exception.CustomerAlreadyRegistered;
import com.homa.customer.usecase.exception.PhotoNotUploaded;
import com.homa.customer.usecase.exception.TermsNotAgreed;
import com.homa.customer.usecase.port.in.CustomerRegistrar;
import com.homa.customer.usecase.port.out.CustomerIEPublisher;
import com.homa.customer.usecase.port.out.CustomerRepository;
import com.homa.customer.usecase.port.out.MediaStore;
import com.homa.ie.events.CustomerProfileChangedIE;
import java.time.Clock;
import java.util.UUID;

/** A person signs in with Google or Apple and registers as a customer (RES-1, RES-2). */
public final class CustomerRegister implements CustomerRegistrar {

    private final CustomerRepository customers;
    private final CustomerIEPublisher publisher;
    private final MediaStore media;
    private final Clock clock;
    private final String currentTermsVersion;

    /** {@code currentTermsVersion} is the version of the Terms of Service a new customer must agree to. */
    public CustomerRegister(
            CustomerRepository customers,
            CustomerIEPublisher publisher,
            MediaStore media,
            Clock clock,
            String currentTermsVersion) {
        this.customers = customers;
        this.publisher = publisher;
        this.media = media;
        this.clock = clock;
        this.currentTermsVersion = currentTermsVersion;
    }

    @Override
    public RegisterCustomerResponse register(RegisterCustomerRequest request) {
        if (customers.findByAccount(request.account()).isPresent()) {
            throw new CustomerAlreadyRegistered("This Google or Apple account already has a customer account");
        }
        if (!currentTermsVersion.equals(request.agreedTermsVersion())) {
            throw new TermsNotAgreed("Agree to the Terms of Service, version " + currentTermsVersion);
        }
        Customer customer = Customer.register(
                CustomerId.generate(),
                request.account(),
                request.name(),
                new HomeAddress(request.address(), request.city(), request.arrivalNote()),
                request.photoKey() == null ? null : new PhotoRef(request.photoKey()),
                new TermsAgreement(request.agreedTermsVersion(), clock.instant()));
        customer.photo().ifPresent(photo -> {
            if (!media.holds(request.account(), photo.key())) {
                throw new PhotoNotUploaded("Upload the profile photo before you register with it");
            }
        });
        customers.save(customer);
        publisher.publish(new CustomerProfileChangedIE(
                UUID.randomUUID().toString(),
                clock.instant(),
                customer.id().value(),
                customer.account(),
                customer.address().address(),
                customer.address().city(),
                customer.address().arrivalNote()));
        return new RegisterCustomerResponse(customer.id().value());
    }
}
