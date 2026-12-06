package com.homa.provider.usecase;

import com.homa.provider.domain.Provider;
import com.homa.provider.usecase.dto.ProviderActionRequest;
import com.homa.provider.usecase.dto.ProviderActionResponse;
import com.homa.provider.usecase.exception.NotTheOwner;
import com.homa.provider.usecase.port.in.ProviderActions;
import com.homa.provider.usecase.port.out.ProviderRepository;

public final class AuthorizeProviderAction implements ProviderActions {

    private final ProviderRepository providers;

    public AuthorizeProviderAction(ProviderRepository providers) {
        this.providers = providers;
    }

    @Override
    public ProviderActionResponse authorize(ProviderActionRequest request) {
        Provider provider = Providers.load(providers, request.providerId());
        if (!provider.subject().equals(request.subject())) {
            throw new NotTheOwner("Only the owner acts for provider " + provider.id());
        }
        return new ProviderActionResponse(provider.id());
    }
}
