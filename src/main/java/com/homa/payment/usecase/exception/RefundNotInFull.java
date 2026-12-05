package com.homa.payment.usecase.exception;

/** A reservation ended with a refund that is not the whole payment. Only full refunds are carried out so far. */
public final class RefundNotInFull extends RuntimeException {

    public RefundNotInFull(String message) {
        super(message);
    }
}
