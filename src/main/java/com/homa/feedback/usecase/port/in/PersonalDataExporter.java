package com.homa.feedback.usecase.port.in;

import com.homa.feedback.usecase.dto.ExportPersonalDataRequest;
import com.homa.feedback.usecase.dto.ExportPersonalDataResponse;

/** Support collects what Feedback holds about a customer, to answer a data request (Compliance). */
public interface PersonalDataExporter {

    ExportPersonalDataResponse export(ExportPersonalDataRequest request);
}
