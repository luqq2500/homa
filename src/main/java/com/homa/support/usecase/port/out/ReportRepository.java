package com.homa.support.usecase.port.out;

import com.homa.support.domain.Report;
import com.homa.support.domain.ReportId;
import java.util.Optional;

/** Where reports are kept. A save made on top of a report that has changed since fails, and the first change wins. */
public interface ReportRepository {

    Optional<Report> find(ReportId id);

    void save(Report report);
}
