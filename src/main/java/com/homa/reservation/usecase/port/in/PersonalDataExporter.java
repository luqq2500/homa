package com.homa.reservation.usecase.port.in;

import com.homa.reservation.usecase.dto.ExportPersonalDataRequest;
import com.homa.reservation.usecase.dto.ExportPersonalDataResponse;

/** Support collects what Reservation holds about a customer, to answer a data request (Compliance). */
public interface PersonalDataExporter {

    ExportPersonalDataResponse export(ExportPersonalDataRequest request);
}
