package com.homa.support.usecase.ie;

import com.homa.ie.events.CustomerDataErasedIE;
import com.homa.support.domain.CustomerId;
import com.homa.support.domain.Report;
import com.homa.support.domain.ReservationFacts;
import com.homa.support.usecase.port.in.CustomerDataErasedIEHandler;
import com.homa.support.usecase.port.out.ReportRepository;
import com.homa.support.usecase.port.out.ReservationFactsRepository;

/**
 * A customer's account was deleted: the account they signed in with is forgotten on every reservation of theirs, and
 * what a resolved report about those reservations says is removed. An open report is kept until it is resolved
 * (Compliance).
 */
public final class HandleCustomerDataErasedIE implements CustomerDataErasedIEHandler {

    private final ReservationFactsRepository reservations;
    private final ReportRepository reports;

    public HandleCustomerDataErasedIE(ReservationFactsRepository reservations, ReportRepository reports) {
        this.reservations = reservations;
        this.reports = reports;
    }

    @Override
    public void handle(CustomerDataErasedIE event) {
        for (ReservationFacts reservation : reservations.findOfCustomer(new CustomerId(event.customerId()))) {
            reservations.save(reservation.withDeletedCustomer());
            for (Report report : reports.findAbout(reservation.reservationId())) {
                if (report.anonymiseForDeletedCustomer()) {
                    reports.save(report);
                }
            }
        }
    }
}
