package com.homa.provider.usecase;

import com.homa.provider.domain.Provider;
import com.homa.provider.usecase.dto.ProviderSignInRequest;
import com.homa.provider.usecase.dto.ProviderSignInResponse;
import com.homa.provider.usecase.port.in.ProviderSignIn;
import com.homa.provider.usecase.port.out.ProviderRepository;

public final class SignInProvider implements ProviderSignIn {

    private final ProviderRepository providers;

    public SignInProvider(ProviderRepository providers) {
        this.providers = providers;
    }

    @Override
    public ProviderSignInResponse signIn(ProviderSignInRequest request) {
        return providers
                .findBySubject(request.subject())
                .map(Provider::id)
                .map(id -> new ProviderSignInResponse(true, id))
                .orElseGet(() -> new ProviderSignInResponse(false, null));
    }
}
