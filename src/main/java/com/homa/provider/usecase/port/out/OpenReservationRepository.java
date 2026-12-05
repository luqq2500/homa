package com.homa.provider.usecase.port.out;

import com.homa.provider.domain.ProviderId;

/**
 * The reservations each provider has open, as Reservation tells it: Requested or Reserved, until it ends or is Completed
 * (SETUP-8). The events can arrive in any order and more than once, so a reservation that was told ended stays ended
 * even if it is told opened afterwards.
 */
public interface OpenReservationRepository {

    void opened(String reservationId, ProviderId provider);

    void closedOut(String reservationId, ProviderId provider);

    int countFor(ProviderId provider);
}
