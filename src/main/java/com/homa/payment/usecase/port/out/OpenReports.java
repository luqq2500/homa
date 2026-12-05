package com.homa.payment.usecase.port.out;

import com.homa.payment.domain.ReservationId;

/**
 * The reports that are open about each reservation, as Support announced them. A payout waits for them to be resolved
 * (PAID-2, PAID-4), and a report can be opened before the payout exists, so they are kept apart from it.
 */
public interface OpenReports {

    /** Notes that the report is open. False when it was noted already. */
    boolean opened(String reportId, ReservationId reservation);

    /** Notes that the report is resolved. False when it was not open. */
    boolean resolved(String reportId);

    int countFor(ReservationId reservation);
}
