package com.homa.chat.usecase.port.in;

import com.homa.chat.usecase.dto.ExportPersonalDataRequest;
import com.homa.chat.usecase.dto.ExportPersonalDataResponse;

/** Support collects what Chat holds about a customer, to answer a data request (Compliance). */
public interface PersonalDataExporter {

    ExportPersonalDataResponse export(ExportPersonalDataRequest request);
}
