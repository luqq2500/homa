package com.homa.payment.usecase.exception;

/** The payment provider could not send the refund (CNL-9). */
public final class RefundRejected extends RuntimeException {

    public RefundRejected(String message) {
        super(message);
    }
}
