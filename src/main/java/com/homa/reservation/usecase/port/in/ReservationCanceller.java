package com.homa.reservation.usecase.port.in;

import com.homa.reservation.usecase.dto.CancelReservationRequest;
import com.homa.reservation.usecase.dto.CancelReservationResponse;

/** A customer cancels a Reserved reservation. */
public interface ReservationCanceller {

    CancelReservationResponse cancel(CancelReservationRequest request);
}
