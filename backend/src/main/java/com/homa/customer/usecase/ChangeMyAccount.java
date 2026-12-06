package com.homa.customer.usecase;

import com.homa.customer.domain.Customer;
import com.homa.customer.usecase.dto.MyAccountChangeRequest;
import com.homa.customer.usecase.dto.MyAccountChangeResponse;
import com.homa.customer.usecase.exception.CustomerNotFound;
import com.homa.customer.usecase.port.in.MyAccountChanger;
import com.homa.customer.usecase.port.out.CustomerRepository;
import com.homa.customer.usecase.port.out.OneTimeCodes;

public final class ChangeMyAccount implements MyAccountChanger {

    private final CustomerRepository customers;
    private final OneTimeCodes codes;
    private final ProfileChanges profileChanges;

    public ChangeMyAccount(CustomerRepository customers, OneTimeCodes codes, ProfileChanges profileChanges) {
        this.customers = customers;
        this.codes = codes;
        this.profileChanges = profileChanges;
    }

    @Override
    public MyAccountChangeResponse change(MyAccountChangeRequest request) {
        Customer customer = customers.findById(request.customerId()).orElseThrow(() -> new CustomerNotFound("There is no customer " + request.customerId()));
        if (request.name() != null) {
            customer = customer.changeName(request.name());
        }
        if (request.photoReference() != null) {
            customer = customer.changePhoto(request.photoReference());
        }
        if (request.address() != null || request.city() != null) {
            customer = customer.changeAddress(request.address(), request.city());
        }
        if (request.arrivalNote() != null) {
            customer = customer.changeArrivalNote(request.arrivalNote());
        }
        boolean newPhone = request.phone() != null && !request.phone().equals(customer.verifiedPhone());
        if (newPhone) {
            customer = customer.changePhone(request.phone());
            codes.send(request.phone());
        }
        customers.save(customer);
        profileChanges.publish(customer);
        return new MyAccountChangeResponse(newPhone);
    }
}
