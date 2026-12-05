package com.homa.reservation.infra.security;

/** The person signed in correctly but is not a Homa Support agent. */
public final class SupportAccessDenied extends RuntimeException {

    public SupportAccessDenied(String message) {
        super(message);
    }
}
