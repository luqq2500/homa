package com.homa.reservation.usecase.port.in;

import com.homa.reservation.usecase.dto.ReservationDeclineRequest;
import com.homa.reservation.usecase.dto.ReservationDeclineResponse;

/** The provider declines a Requested reservation; the customer is refunded in full (RES-16). */
public interface ReservationDecliner {

    ReservationDeclineResponse decline(ReservationDeclineRequest request);
}
