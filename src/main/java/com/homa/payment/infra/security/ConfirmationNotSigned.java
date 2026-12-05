package com.homa.payment.infra.security;

/** A payment confirmation did not come from the payment provider: it has no signature, or the signature is wrong. */
public final class ConfirmationNotSigned extends RuntimeException {

    public ConfirmationNotSigned(String message) {
        super(message);
    }
}
