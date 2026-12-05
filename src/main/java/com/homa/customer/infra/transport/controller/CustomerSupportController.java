package com.homa.customer.infra.transport.controller;

import com.homa.customer.usecase.dto.DeleteCustomerAccountRequest;
import com.homa.customer.usecase.port.in.CustomerAccountDeleter;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** What Homa's staff do with a customer's account, in the admin console. */
@RestController
public class CustomerSupportController {

    private final CustomerAccountDeleter deleter;

    public CustomerSupportController(CustomerAccountDeleter deleter) {
        this.deleter = deleter;
    }

    /** Deletes a customer's account on their request. Payment records stay. */
    @DeleteMapping("/support/customers/{customerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(SignedInStaff staff, @PathVariable("customerId") String customerId) {
        deleter.delete(new DeleteCustomerAccountRequest(customerId));
    }
}
