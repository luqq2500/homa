package com.homa.support.usecase.ie;

import com.homa.ie.events.ReservationEndedIE;
import com.homa.support.domain.ProviderId;
import com.homa.support.domain.ReservationFacts;
import com.homa.support.domain.ReservationId;
import com.homa.support.usecase.exception.ReservationNotFound;
import com.homa.support.usecase.port.in.ReservationEndedIEHandler;
import com.homa.support.usecase.port.out.ProviderIncidents;
import com.homa.support.usecase.port.out.ReservationFactsRepository;

/**
 * A reservation ended without being completed. One that ended before its job start has no Protection Window to report in
 * (REPORT-1), and one the provider cancelled counts toward a suspension (REPORT-10, HANDLE-2). A suspension's own
 * cancellations are not the provider's, so they are not counted. A reservation Support does not know yet is not handled,
 * so the event is delivered again.
 */
public final class HandleReservationEndedIE implements ReservationEndedIEHandler {

    private static final String PROVIDER_CANCELLED = "PROVIDER_CANCELLED";

    private final ReservationFactsRepository facts;
    private final ProviderIncidents incidents;

    public HandleReservationEndedIE(ReservationFactsRepository facts, ProviderIncidents incidents) {
        this.facts = facts;
        this.incidents = incidents;
    }

    @Override
    public void handle(ReservationEndedIE event) {
        ReservationFacts reservation = facts.find(new ReservationId(event.reservationId()))
                .orElseThrow(() -> new ReservationNotFound("Support does not know reservation " + event.reservationId() + " yet"));
        if (event.endedBeforeStart()) {
            facts.save(reservation.endedBeforeTheJob());
        }
        if (PROVIDER_CANCELLED.equals(event.cause())) {
            incidents.record(
                    new ProviderId(event.providerId()),
                    new ProviderIncidents.Incident(
                            ProviderIncidents.Kind.CANCELLATION, event.reservationId(), event.occurredAt()));
        }
    }
}
