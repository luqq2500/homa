package com.homa.payment.domain;

/** Where a payout stands. A released or cancelled payout is final, and one that needs Support waits for Support. */
public enum PayoutStatus {
    /** Waiting for the Protection Window to end, for every report to be resolved, and for a verified account (PAID-2). */
    WAITING("Waiting"),
    RELEASED("Released"),
    /** The first transfer failed, and one more is tried (PAID-6). */
    RETRYING("Retrying"),
    /** The transfer failed again, so Support takes over (PAID-6). */
    NEEDS_SUPPORT("Needs Support"),
    /** The reservation was cancelled after the job was Completed, so nothing is owed (REPORT-7). */
    CANCELLED("Cancelled");

    private final String label;

    PayoutStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
