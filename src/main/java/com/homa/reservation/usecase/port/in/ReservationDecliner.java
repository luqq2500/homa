package com.homa.reservation.usecase.port.in;

import com.homa.reservation.usecase.dto.DeclineReservationRequest;
import com.homa.reservation.usecase.dto.DeclineReservationResponse;

/** A provider declines a request. */
public interface ReservationDecliner {

    DeclineReservationResponse decline(DeclineReservationRequest request);
}
