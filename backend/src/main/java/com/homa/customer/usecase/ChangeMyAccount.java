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
        boolean newPhone = isNewPhone(customer, request);
        Customer changed = withAddress(withDetails(customer, request), request);
        if (newPhone) {
            changed = changed.changePhone(request.phone());
            codes.send(request.phone());
        }
        customers.save(changed);
        profileChanges.publish(changed);
        return new MyAccountChangeResponse(newPhone);
    }

    private static boolean isNewPhone(Customer customer, MyAccountChangeRequest request) {
        return request.phone() != null && !request.phone().equals(customer.verifiedPhone());
    }

    private static Customer withDetails(Customer customer, MyAccountChangeRequest request) {
        Customer changed = customer;
        if (request.name() != null) {
            changed = changed.changeName(request.name());
        }
        if (request.photoReference() != null) {
            changed = changed.changePhoto(request.photoReference());
        }
        if (request.arrivalNote() != null) {
            changed = changed.changeArrivalNote(request.arrivalNote());
        }
        return changed;
    }

    /** The address and its city go together: one address (CUS-4). */
    private static Customer withAddress(Customer customer, MyAccountChangeRequest request) {
        return request.address() == null && request.city() == null ? customer : customer.changeAddress(request.address(), request.city());
    }
}
