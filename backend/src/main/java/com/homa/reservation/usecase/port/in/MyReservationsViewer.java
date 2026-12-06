package com.homa.reservation.usecase.port.in;

import com.homa.reservation.usecase.dto.MyReservationsRequest;
import com.homa.reservation.usecase.dto.MyReservationsResponse;

/** The customer's reservations, upcoming first, each with its status, provider, job time and total (RES-29). */
public interface MyReservationsViewer {

    MyReservationsResponse view(MyReservationsRequest request);
}
