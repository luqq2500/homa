package com.homa.support.usecase.port.out;

import com.homa.support.domain.ProviderId;
import com.homa.support.domain.ReservationFacts;
import com.homa.support.domain.ReservationId;
import java.util.Optional;

/** Where Support keeps what it knows of each reservation, from Reservation's events. */
public interface ReservationFactsRepository {

    Optional<ReservationFacts> find(ReservationId id);

    void save(ReservationFacts facts);

    /** Whether Support knows any reservation of the provider. */
    boolean knowsProvider(ProviderId provider);
}
