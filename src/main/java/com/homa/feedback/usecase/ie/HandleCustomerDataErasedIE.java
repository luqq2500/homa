package com.homa.feedback.usecase.ie;

import com.homa.feedback.domain.CustomerId;
import com.homa.feedback.usecase.port.in.CustomerDataErasedIEHandler;
import com.homa.feedback.usecase.port.out.CompletedReservationRepository;
import com.homa.ie.events.CustomerDataErasedIE;

/** A customer's data was erased: their account and the words of their ratings go, and the stars stay (Compliance). */
public final class HandleCustomerDataErasedIE implements CustomerDataErasedIEHandler {

    private final CompletedReservationRepository reservations;

    public HandleCustomerDataErasedIE(CompletedReservationRepository reservations) {
        this.reservations = reservations;
    }

    @Override
    public void handle(CustomerDataErasedIE event) {
        reservations.findOfCustomer(new CustomerId(event.customerId())).forEach(reservation -> {
            reservation.eraseCustomer();
            reservations.save(reservation);
        });
    }
}
