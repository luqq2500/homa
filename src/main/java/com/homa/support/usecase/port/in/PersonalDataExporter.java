package com.homa.support.usecase.port.in;

import com.homa.support.usecase.dto.ExportPersonalDataRequest;
import com.homa.support.usecase.dto.ExportPersonalDataResponse;

/** Support collects what Support holds about a customer, to answer a data request (Compliance). */
public interface PersonalDataExporter {

    ExportPersonalDataResponse export(ExportPersonalDataRequest request);
}
