package com.homa.provider.usecase;

import com.homa.provider.domain.Provider;
import com.homa.provider.domain.SignInProvider;
import com.homa.provider.domain.SignInSubject;
import com.homa.provider.usecase.exception.ProviderNotFound;
import com.homa.provider.usecase.port.out.ProviderRepository;

/** Finds the provider that the signed-in user is: the provider does everything in the app for itself (SETUP-3). */
public final class SignedInProviders {

    private final ProviderRepository providers;

    public SignedInProviders(ProviderRepository providers) {
        this.providers = providers;
    }

    static SignInSubject subjectOf(String signInProvider, String signInSubject) {
        return new SignInSubject(SignInProvider.valueOf(signInProvider), signInSubject);
    }

    Provider providerOf(String signInProvider, String signInSubject) {
        return providers
                .findBySignInSubject(subjectOf(signInProvider, signInSubject))
                .orElseThrow(() -> new ProviderNotFound("This account has no provider"));
    }
}
