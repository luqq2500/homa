package com.homa.reservation.usecase;

import com.homa.reservation.domain.CustomerDetailsForProvider;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.usecase.dto.RequestInboxRequest;
import com.homa.reservation.usecase.dto.RequestInboxResponse;
import com.homa.reservation.usecase.port.in.RequestInboxViewer;
import com.homa.reservation.usecase.port.out.ReservationRepository;
import java.util.Comparator;

public final class ViewRequestInbox implements RequestInboxViewer {

    private final ReservationRepository reservations;

    public ViewRequestInbox(ReservationRepository reservations) {
        this.reservations = reservations;
    }

    /** Requested reservations, the soonest acceptance deadline first (RES-30). The customer shows as name and city only (RES-31). */
    @Override
    public RequestInboxResponse view(RequestInboxRequest request) {
        return new RequestInboxResponse(reservations.requestedOfProvider(request.providerId()).stream()
                .sorted(Comparator.comparing(Reservation::acceptanceDeadline))
                .map(r -> {
                    CustomerDetailsForProvider customer = r.customerDetailsForProvider();
                    return new RequestInboxResponse.Item(r.id(), customer.name(), customer.city(), r.jobTime().start(), r.jobTime().end(),
                            r.checkout().helpers(), r.checkout().jobs(), r.total(), r.acceptanceDeadline());
                })
                .toList());
    }
}
