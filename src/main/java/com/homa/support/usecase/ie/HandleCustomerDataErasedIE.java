package com.homa.support.usecase.ie;

import com.homa.ie.events.CustomerDataErasedIE;
import com.homa.support.domain.CustomerId;
import com.homa.support.domain.Report;
import com.homa.support.domain.ReservationFacts;
import com.homa.support.usecase.port.in.CustomerDataErasedIEHandler;
import com.homa.support.usecase.port.out.MediaStore;
import com.homa.support.usecase.port.out.ReportRepository;
import com.homa.support.usecase.port.out.ReservationFactsRepository;
import java.util.List;

/**
 * A customer's account was deleted: the account they signed in with is forgotten on every reservation of theirs, and
 * what a resolved report about those reservations says is removed. An open report is kept until it is resolved
 * (Compliance).
 */
public final class HandleCustomerDataErasedIE implements CustomerDataErasedIEHandler {

    private final ReservationFactsRepository reservations;
    private final ReportRepository reports;
    private final MediaStore media;

    public HandleCustomerDataErasedIE(
            ReservationFactsRepository reservations, ReportRepository reports, MediaStore media) {
        this.reservations = reservations;
        this.reports = reports;
        this.media = media;
    }

    @Override
    public void handle(CustomerDataErasedIE event) {
        for (ReservationFacts reservation : reservations.findOfCustomer(new CustomerId(event.customerId()))) {
            reservations.save(reservation.withDeletedCustomer());
            for (Report report : reports.findAbout(reservation.reservationId())) {
                List<String> photos = report.photos();
                if (report.anonymiseForDeletedCustomer()) {
                    photos.forEach(media::delete);
                }
                reports.save(report);
            }
        }
    }
}
