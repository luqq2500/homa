package com.homa.payment.usecase.port.in;

import com.homa.payment.usecase.dto.ExportPersonalDataRequest;
import com.homa.payment.usecase.dto.ExportPersonalDataResponse;

/** Support collects what Payment holds about a customer, to answer a data request (Compliance). */
public interface PersonalDataExporter {

    ExportPersonalDataResponse export(ExportPersonalDataRequest request);
}
