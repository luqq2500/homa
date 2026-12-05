package com.homa.reservation.usecase.port.out;

import com.homa.reservation.domain.Checkout;
import com.homa.reservation.domain.ReservationId;
import java.util.Optional;

public interface CheckoutRepository {

    Optional<Checkout> find(ReservationId id);

    void save(Checkout checkout);
}
