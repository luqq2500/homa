package com.homa.support.usecase.port.in;

import com.homa.support.usecase.dto.ResolveReportRequest;
import com.homa.support.usecase.dto.ResolveReportResponse;

/** Support settles a report case by case, and Homa pays nothing for it (REPORT-9). */
public interface ReportResolver {

    ResolveReportResponse resolve(ResolveReportRequest request);
}
