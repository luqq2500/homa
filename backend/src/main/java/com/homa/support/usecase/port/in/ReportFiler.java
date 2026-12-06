package com.homa.support.usecase.port.in;

import com.homa.support.usecase.dto.ReportFilingRequest;
import com.homa.support.usecase.dto.ReportFilingResponse;

/** The customer or the provider reports a problem during the Protection Window; a case opens and the other side is told (RPT-1 to RPT-3, SUP-2). */
public interface ReportFiler {

    ReportFilingResponse file(ReportFilingRequest request);
}
