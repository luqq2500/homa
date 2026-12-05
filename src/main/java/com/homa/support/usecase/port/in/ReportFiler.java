package com.homa.support.usecase.port.in;

import com.homa.support.usecase.dto.FileReportRequest;
import com.homa.support.usecase.dto.FileReportResponse;

/** The customer or the provider of a reservation reports a problem with it (REPORT-1 to REPORT-4, REPORT-8). */
public interface ReportFiler {

    FileReportResponse file(FileReportRequest request);
}
