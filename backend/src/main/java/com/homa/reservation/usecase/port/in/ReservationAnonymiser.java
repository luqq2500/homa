package com.homa.reservation.usecase.port.in;

import com.homa.reservation.usecase.dto.ReservationAnonymisationRequest;
import com.homa.reservation.usecase.dto.ReservationAnonymisationResponse;

/** Clears the personal data of reservations 12 months after their Protection Window, unless a report or case is open (Compliance list). Runs on a schedule. */
public interface ReservationAnonymiser {

    ReservationAnonymisationResponse anonymiseDue(ReservationAnonymisationRequest request);
}
