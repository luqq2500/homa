package com.homa.reservation.usecase.port.in;

import com.homa.reservation.usecase.dto.AvailabilityRequest;
import com.homa.reservation.usecase.dto.AvailabilityResponse;

/** The start times checkout would accept for a provider on a day, so the app offers only valid choices (RES-2 to RES-5, RES-28). */
public interface AvailabilityViewer {

    AvailabilityResponse view(AvailabilityRequest request);
}
