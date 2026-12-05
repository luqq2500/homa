package com.homa.reservation.usecase.port.in;

import com.homa.reservation.usecase.dto.AcceptReservationRequest;
import com.homa.reservation.usecase.dto.AcceptReservationResponse;

/** A provider accepts a request. */
public interface ReservationAcceptor {

    AcceptReservationResponse accept(AcceptReservationRequest request);
}
