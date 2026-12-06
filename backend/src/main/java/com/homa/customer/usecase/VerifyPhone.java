package com.homa.customer.usecase;

import com.homa.customer.domain.Customer;
import com.homa.customer.usecase.dto.PhoneVerificationRequest;
import com.homa.customer.usecase.dto.PhoneVerificationResponse;
import com.homa.customer.usecase.exception.CustomerNotFound;
import com.homa.customer.usecase.port.in.PhoneVerifier;
import com.homa.customer.usecase.port.out.CustomerRepository;
import com.homa.customer.usecase.port.out.OneTimeCodes;

public final class VerifyPhone implements PhoneVerifier {

    private final CustomerRepository customers;
    private final OneTimeCodes codes;
    private final ProfileChanges profileChanges;

    public VerifyPhone(CustomerRepository customers, OneTimeCodes codes, ProfileChanges profileChanges) {
        this.customers = customers;
        this.codes = codes;
        this.profileChanges = profileChanges;
    }

    @Override
    public PhoneVerificationResponse verify(PhoneVerificationRequest request) {
        Customer customer = customers.findById(request.customerId()).orElseThrow(() -> new CustomerNotFound("There is no customer " + request.customerId()));
        String pending = customer.pendingPhone();
        if (pending == null || !codes.matches(pending, request.code())) {
            return new PhoneVerificationResponse(false);
        }
        Customer verified = customer.phoneVerified(pending);
        customers.save(verified);
        profileChanges.publish(verified);
        return new PhoneVerificationResponse(true);
    }
}
