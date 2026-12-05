package com.homa.reservation.domain;

/** Where a reservation stands. Completed, Withdrawn, Declined, Expired and Cancelled are final. */
public enum ReservationStatus {
    REQUESTED("Requested", false),
    RESERVED("Reserved", false),
    COMPLETED("Completed", true),
    WITHDRAWN("Withdrawn", true),
    DECLINED("Declined", true),
    EXPIRED("Expired", true),
    CANCELLED("Cancelled", true);

    private final String label;
    private final boolean ended;

    ReservationStatus(String label, boolean ended) {
        this.label = label;
        this.ended = ended;
    }

    public String label() {
        return label;
    }

    /** True once the reservation is over, and its time is free again. */
    public boolean ended() {
        return ended;
    }
}
