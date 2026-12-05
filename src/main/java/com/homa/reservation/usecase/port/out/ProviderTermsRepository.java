package com.homa.reservation.usecase.port.out;

import com.homa.reservation.domain.ProviderId;
import com.homa.reservation.domain.ProviderTerms;
import java.util.Optional;

public interface ProviderTermsRepository {

    Optional<ProviderTerms> find(ProviderId providerId);

    void save(ProviderTerms terms);
}
