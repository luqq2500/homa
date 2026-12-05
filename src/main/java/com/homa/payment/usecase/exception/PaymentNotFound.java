package com.homa.payment.usecase.exception;

/**
 * There is no such payment to act on for the person asking. A checkout that belongs to someone else reads the same,
 * so nobody can find out which checkouts exist.
 */
public final class PaymentNotFound extends RuntimeException {

    public PaymentNotFound(String message) {
        super(message);
    }
}
