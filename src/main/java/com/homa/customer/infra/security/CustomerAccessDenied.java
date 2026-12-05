package com.homa.customer.infra.security;

/** The person signed in correctly but is not a Homa staff member. */
public final class CustomerAccessDenied extends RuntimeException {

    public CustomerAccessDenied(String message) {
        super(message);
    }
}
