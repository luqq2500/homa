package com.homa.reservation.usecase.port.in;

import com.homa.reservation.usecase.dto.ReservationWithdrawalRequest;
import com.homa.reservation.usecase.dto.ReservationWithdrawalResponse;

/** The customer withdraws a Requested reservation for free (CNL-2). */
public interface ReservationWithdrawer {

    ReservationWithdrawalResponse withdraw(ReservationWithdrawalRequest request);
}
