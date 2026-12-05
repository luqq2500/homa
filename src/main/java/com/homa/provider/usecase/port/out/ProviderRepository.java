package com.homa.provider.usecase.port.out;

import com.homa.provider.domain.Provider;
import com.homa.provider.domain.ProviderId;
import com.homa.provider.domain.SignInSubject;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProviderRepository {

    Optional<Provider> findById(ProviderId id);

    Optional<Provider> findBySignInSubject(SignInSubject subject);

    List<Provider> findAllById(Collection<ProviderId> ids);

    void save(Provider provider);
}
