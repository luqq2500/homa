package com.homa.support.usecase.port.in;

import com.homa.support.usecase.dto.ReportResolutionRequest;
import com.homa.support.usecase.dto.ReportResolutionResponse;

/** Support resolves a report by choosing its outcome; Reservation then applies the refund or fee (SUP-5, RPT-11). Resolving a customer's report offers Suspend (RPT-12). */
public interface ReportResolver {

    ReportResolutionResponse resolve(ReportResolutionRequest request);
}
