package com.homa.reservation.domain.exception;

import com.homa.reservation.domain.RejectionReason;

/** The time, the homeowner or the provider cannot take this reservation. The reason says which. */
public final class CannotReserve extends ReservationRuleViolation {

    private final RejectionReason reason;

    public CannotReserve(RejectionReason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public RejectionReason reason() {
        return reason;
    }
}
