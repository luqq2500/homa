package com.homa.payment.domain.exception;

/** A rule of payments was broken. The message says which, in words a customer can read. */
public class PaymentRuleViolation extends RuntimeException {

    public PaymentRuleViolation(String message) {
        super(message);
    }
}
