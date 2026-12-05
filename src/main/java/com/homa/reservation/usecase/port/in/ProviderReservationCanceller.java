package com.homa.reservation.usecase.port.in;

import com.homa.reservation.usecase.dto.ProviderCancelReservationRequest;
import com.homa.reservation.usecase.dto.ProviderCancelReservationResponse;

/** A provider cancels a Reserved reservation. */
public interface ProviderReservationCanceller {

    ProviderCancelReservationResponse cancel(ProviderCancelReservationRequest request);
}
