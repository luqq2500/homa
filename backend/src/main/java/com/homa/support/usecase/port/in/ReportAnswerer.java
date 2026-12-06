package com.homa.support.usecase.port.in;

import com.homa.support.usecase.dto.ReportAnswerRequest;
import com.homa.support.usecase.dto.ReportAnswerResponse;

/** The other side answers a report (RPT-5). */
public interface ReportAnswerer {

    ReportAnswerResponse answer(ReportAnswerRequest request);
}
