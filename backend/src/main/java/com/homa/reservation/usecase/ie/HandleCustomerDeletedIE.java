package com.homa.reservation.usecase.ie;

import com.homa.ie.events.CustomerDeletedIE;
import com.homa.reservation.usecase.port.in.CustomerDeletedIEHandler;
import com.homa.reservation.usecase.port.out.CustomerProfiles;
import com.homa.reservation.usecase.port.out.ReservationRepository;

public final class HandleCustomerDeletedIE implements CustomerDeletedIEHandler {

    private final ReservationRepository reservations;
    private final CustomerProfiles profiles;

    public HandleCustomerDeletedIE(ReservationRepository reservations, CustomerProfiles profiles) {
        this.reservations = reservations;
        this.profiles = profiles;
    }

    @Override
    public void handle(CustomerDeletedIE event) {
        profiles.delete(event.customerId());
        reservations.ofCustomer(event.customerId()).forEach(r -> reservations.save(r.anonymise()));
    }
}
