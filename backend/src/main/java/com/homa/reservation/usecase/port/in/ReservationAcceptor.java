package com.homa.reservation.usecase.port.in;

import com.homa.reservation.usecase.dto.ReservationAcceptanceRequest;
import com.homa.reservation.usecase.dto.ReservationAcceptanceResponse;

/** The provider accepts a Requested reservation by its deadline (RES-13). */
public interface ReservationAcceptor {

    ReservationAcceptanceResponse accept(ReservationAcceptanceRequest request);
}
