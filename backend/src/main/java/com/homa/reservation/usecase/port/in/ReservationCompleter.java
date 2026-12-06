package com.homa.reservation.usecase.port.in;

import com.homa.reservation.usecase.dto.ReservationCompletionRequest;
import com.homa.reservation.usecase.dto.ReservationCompletionResponse;

/** The provider marks a reservation Completed after the job end, with live media (RES-19, RES-20). */
public interface ReservationCompleter {

    ReservationCompletionResponse complete(ReservationCompletionRequest request);
}
