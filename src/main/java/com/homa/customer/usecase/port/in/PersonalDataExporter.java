package com.homa.customer.usecase.port.in;

import com.homa.customer.usecase.dto.ExportPersonalDataRequest;
import com.homa.customer.usecase.dto.ExportPersonalDataResponse;

/** Support collects what the Customer context holds about a customer, to answer a data request (Compliance). */
public interface PersonalDataExporter {

    ExportPersonalDataResponse export(ExportPersonalDataRequest request);
}
