package com.homa.support.usecase.port.out;

import com.homa.support.domain.ProviderId;
import com.homa.support.domain.Suspension;
import java.util.Optional;

/** Where suspensions are kept. A provider has at most one that is active. */
public interface SuspensionRepository {

    Optional<Suspension> findActive(ProviderId provider);

    /** Stores a new suspension, or the lifting of the active one. */
    void save(Suspension suspension);
}
