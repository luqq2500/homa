package com.homa.reservation.usecase.port.in;

import com.homa.reservation.usecase.dto.ViewReservationRequest;
import com.homa.reservation.usecase.dto.ViewReservationResponse;

/** The customer or the provider of a reservation looks at it. */
public interface ReservationViewer {

    ViewReservationResponse view(ViewReservationRequest request);
}
