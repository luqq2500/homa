package com.homa.reservation.domain.exception;

/** A rule of reservations was broken. The message says which, in words a customer or a provider can read. */
public class ReservationRuleViolation extends RuntimeException {

    public ReservationRuleViolation(String message) {
        super(message);
    }
}
