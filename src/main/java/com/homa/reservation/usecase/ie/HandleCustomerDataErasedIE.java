package com.homa.reservation.usecase.ie;

import com.homa.ie.events.CustomerDataErasedIE;
import com.homa.reservation.domain.CustomerId;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.port.in.CustomerDataErasedIEHandler;
import com.homa.reservation.usecase.port.out.CustomerProfileRepository;
import com.homa.reservation.usecase.port.out.ReservationRepository;

/**
 * A customer's account was deleted: the address on their profile is forgotten and every reservation that ended loses its
 * address, arrival note and photos. A reservation still open keeps its address until the job is done. The IDs and money
 * stay (Compliance).
 */
public final class HandleCustomerDataErasedIE implements CustomerDataErasedIEHandler {

    private final CustomerProfileRepository profiles;
    private final ReservationRepository reservations;

    public HandleCustomerDataErasedIE(CustomerProfileRepository profiles, ReservationRepository reservations) {
        this.profiles = profiles;
        this.reservations = reservations;
    }

    @Override
    public void handle(CustomerDataErasedIE event) {
        CustomerId customer = new CustomerId(event.customerId());
        profiles.delete(customer);
        for (Reservation reservation : reservations.findOfCustomer(customer)) {
            if (reservation.anonymiseForDeletedCustomer()) {
                reservations.save(reservation);
            }
        }
    }
}
