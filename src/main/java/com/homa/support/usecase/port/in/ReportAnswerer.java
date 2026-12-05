package com.homa.support.usecase.port.in;

import com.homa.support.usecase.dto.AnswerReportRequest;
import com.homa.support.usecase.dto.AnswerReportResponse;

/** The other side of a report answers it (REPORT-5). */
public interface ReportAnswerer {

    AnswerReportResponse answer(AnswerReportRequest request);
}
