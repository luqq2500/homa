package com.homa.reservation.domain;

/**
 * Why a reservation ended as Cancelled. Provider cancellations count toward suspension (HANDLE-2), and so do confirmed
 * Provider No Shows (REPORT-6); a suspension cancels what is left without counting against the provider (REPORT-11).
 */
public enum EndCause {
    CUSTOMER_CANCELLED,
    PROVIDER_CANCELLED,
    /** Support confirmed the provider did not come, or left before the job end (REPORT-6, REPORT-7). */
    PROVIDER_NO_SHOW,
    /** Support confirmed the customer was not there (REPORT-8). */
    CUSTOMER_NO_SHOW,
    /** The provider was suspended (REPORT-11). */
    SUSPENDED
}
