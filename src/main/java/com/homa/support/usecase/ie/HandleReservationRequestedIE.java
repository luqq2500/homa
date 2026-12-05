package com.homa.support.usecase.ie;

import com.homa.ie.events.ReservationRequestedIE;
import com.homa.support.domain.CustomerId;
import com.homa.support.domain.ProviderId;
import com.homa.support.domain.ReservationFacts;
import com.homa.support.domain.ReservationId;
import com.homa.support.usecase.port.in.ReservationRequestedIEHandler;
import com.homa.support.usecase.port.out.ReservationFactsRepository;

/** A reservation was Requested: Support learns who its parties are and when its job and Protection Window are (REPORT-1). Told twice, it keeps the first. */
public final class HandleReservationRequestedIE implements ReservationRequestedIEHandler {

    private final ReservationFactsRepository facts;

    public HandleReservationRequestedIE(ReservationFactsRepository facts) {
        this.facts = facts;
    }

    @Override
    public void handle(ReservationRequestedIE event) {
        ReservationId id = new ReservationId(event.reservationId());
        if (facts.find(id).isPresent()) {
            return;
        }
        facts.save(new ReservationFacts(
                id,
                new CustomerId(event.customerId()),
                event.customerAccount(),
                new ProviderId(event.providerId()),
                event.providerAccount(),
                event.jobStart(),
                event.protectionWindowEnd(),
                false));
    }
}
