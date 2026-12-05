package com.homa.payment.usecase.exception;

/** The payment provider could not send a payout to the provider's account. */
public final class TransferFailed extends RuntimeException {

    public TransferFailed(String message) {
        super(message);
    }

    public TransferFailed(String message, Throwable cause) {
        super(message, cause);
    }
}
