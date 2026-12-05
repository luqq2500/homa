package com.homa.support.usecase.port.out;

import com.homa.support.domain.CustomerId;
import com.homa.support.domain.ProviderId;
import com.homa.support.domain.ReservationFacts;
import com.homa.support.domain.ReservationId;
import java.util.List;
import java.util.Optional;

/** Where Support keeps what it knows of each reservation, from Reservation's events. */
public interface ReservationFactsRepository {

    Optional<ReservationFacts> find(ReservationId id);

    void save(ReservationFacts facts);

    /** What Support knows of the reservations of a customer. */
    List<ReservationFacts> findOfCustomer(CustomerId customer);

    /** Whether Support knows any reservation of the provider. */
    boolean knowsProvider(ProviderId provider);
}
