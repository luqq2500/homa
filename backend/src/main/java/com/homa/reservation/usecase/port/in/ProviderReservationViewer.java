package com.homa.reservation.usecase.port.in;

import com.homa.reservation.usecase.dto.ProviderReservationRequest;
import com.homa.reservation.usecase.dto.ProviderReservationResponse;

/** A reservation as its provider sees it: the helpers and job start (RES-17), and the customer shaped by status (RES-31). */
public interface ProviderReservationViewer {

    ProviderReservationResponse view(ProviderReservationRequest request);
}
