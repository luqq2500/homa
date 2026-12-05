package com.homa.reservation.usecase.port.out;

import com.homa.reservation.domain.ReservationId;

/** The reports that are open about each reservation, as Support announced them. A reservation in one keeps its personal data. */
public interface OpenReports {

    /** Notes that the report is open. */
    void opened(String reportId, ReservationId reservation);

    /** Notes that the report is resolved. */
    void resolved(String reportId);

    boolean anyOpenAbout(ReservationId reservation);
}
