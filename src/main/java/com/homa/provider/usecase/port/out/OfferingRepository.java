package com.homa.provider.usecase.port.out;

import com.homa.provider.domain.Offering;
import com.homa.provider.domain.ProviderId;
import java.util.List;
import java.util.Optional;

public interface OfferingRepository {

    Optional<Offering> findByProviderId(ProviderId providerId);

    /** The offerings that cover the city. */
    List<Offering> findByCity(String city);

    void save(Offering offering);
}
