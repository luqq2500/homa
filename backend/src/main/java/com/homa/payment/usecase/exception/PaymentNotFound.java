package com.homa.payment.usecase.exception;

/** There is no payment due for that checkout. */
public final class PaymentNotFound extends RuntimeException {

    public PaymentNotFound(String message) {
        super(message);
    }
}
