package com.homa.reservation.usecase.port.out;

import com.homa.ie.port.ReservationIE;

public interface ReservationIEPublisher {

    void publish(ReservationIE event);
}
