package com.homa.support.usecase.port.out;

import com.homa.support.domain.Report;
import com.homa.support.domain.ReportId;
import com.homa.support.domain.ReservationId;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Where reports are kept. A save made on top of a report that has changed since fails, and the first change wins. */
public interface ReportRepository {

    Optional<Report> find(ReportId id);

    /** Every report about a reservation. */
    List<Report> findAbout(ReservationId reservation);

    /**
     * The resolved reports filed at or before {@code before} that still hold their words: the ones that may be due for
     * clearing. Whether one is due is the report's to say.
     */
    List<Report> findResolvedHoldingContentFiledBy(Instant before);

    void save(Report report);
}
