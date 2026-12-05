package com.homa.reservation.usecase.port.in;

import com.homa.reservation.usecase.dto.WithdrawReservationRequest;
import com.homa.reservation.usecase.dto.WithdrawReservationResponse;

/** A customer withdraws a request. */
public interface ReservationWithdrawer {

    WithdrawReservationResponse withdraw(WithdrawReservationRequest request);
}
