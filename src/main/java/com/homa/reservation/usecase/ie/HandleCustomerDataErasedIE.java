package com.homa.reservation.usecase.ie;

import com.homa.ie.events.CustomerDataErasedIE;
import com.homa.reservation.domain.CustomerId;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.port.in.CustomerDataErasedIEHandler;
import com.homa.reservation.usecase.port.out.CustomerProfileRepository;
import com.homa.reservation.usecase.port.out.MediaStore;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.util.List;

/**
 * A customer's account was deleted: the address on their profile is forgotten and every reservation that ended loses its
 * address, arrival note and photos. A reservation still open keeps its address until the job is done. The IDs and money
 * stay (Compliance).
 */
public final class HandleCustomerDataErasedIE implements CustomerDataErasedIEHandler {

    private final CustomerProfileRepository profiles;
    private final ReservationRepository reservations;
    private final MediaStore media;

    public HandleCustomerDataErasedIE(
            CustomerProfileRepository profiles, ReservationRepository reservations, MediaStore media) {
        this.profiles = profiles;
        this.reservations = reservations;
        this.media = media;
    }

    @Override
    public void handle(CustomerDataErasedIE event) {
        CustomerId customer = new CustomerId(event.customerId());
        profiles.delete(customer);
        for (Reservation reservation : reservations.findOfCustomer(customer)) {
            // A reservation still open has no photos yet, so what is deleted is exactly what was cleared.
            List<String> photos = reservation.afterPhotos();
            reservation.anonymiseForDeletedCustomer();
            photos.forEach(media::delete);
            reservations.save(reservation);
        }
    }
}
