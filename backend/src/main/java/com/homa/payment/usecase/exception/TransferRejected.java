package com.homa.payment.usecase.exception;

/** The payment provider could not transfer the payout (RES-27). */
public final class TransferRejected extends RuntimeException {

    public TransferRejected(String message) {
        super(message);
    }
}
