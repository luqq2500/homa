package com.homa.support.usecase.port.out;

import com.homa.support.domain.ProviderId;
import java.time.Instant;
import java.util.List;

/**
 * The cancellations and confirmed no-shows of a provider, which Support sees before it suspends one (REPORT-10, HANDLE-2).
 * Each reservation counts once for each kind.
 */
public interface ProviderIncidents {

    enum Kind {
        CANCELLATION,
        NO_SHOW
    }

    record Incident(Kind kind, String reservationId, Instant at) {}

    void record(ProviderId provider, Incident incident);

    /** Every incident of the provider, the oldest first. */
    List<Incident> of(ProviderId provider);
}
