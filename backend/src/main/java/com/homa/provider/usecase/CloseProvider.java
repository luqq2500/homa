package com.homa.provider.usecase;

import com.homa.provider.domain.Provider;
import com.homa.provider.usecase.dto.ProviderClosureRequest;
import com.homa.provider.usecase.dto.ProviderClosureResponse;
import com.homa.provider.usecase.port.in.ProviderCloser;
import com.homa.provider.usecase.port.out.ProviderOpenReservations;
import com.homa.provider.usecase.port.out.ProviderRepository;

public final class CloseProvider implements ProviderCloser {

    private final ProviderRepository providers;
    private final ProviderOpenReservations openReservations;
    private final ProviderTermsPublisher terms;

    public CloseProvider(ProviderRepository providers, ProviderOpenReservations openReservations, ProviderTermsPublisher terms) {
        this.providers = providers;
        this.openReservations = openReservations;
        this.terms = terms;
    }

    @Override
    public ProviderClosureResponse close(ProviderClosureRequest request) {
        Provider provider = Providers.load(providers, request.providerId());
        Provider closed = provider.close(openReservations.of(provider.id()));
        providers.save(closed);
        terms.publish(closed.id());
        return new ProviderClosureResponse(closed.closed());
    }
}
