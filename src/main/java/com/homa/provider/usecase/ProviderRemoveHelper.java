package com.homa.provider.usecase;

import com.homa.provider.domain.PersonId;
import com.homa.provider.domain.Provider;
import com.homa.provider.usecase.dto.RemoveHelperRequest;
import com.homa.provider.usecase.port.in.HelperRemover;
import com.homa.provider.usecase.port.out.ProviderRepository;

/** The provider removes a helper who no longer works for them (TEAM-4). */
public final class ProviderRemoveHelper implements HelperRemover {

    private final SignedInProviders signedIn;
    private final ProviderRepository providers;
    private final ProviderAnnouncer announcer;

    public ProviderRemoveHelper(SignedInProviders signedIn, ProviderRepository providers, ProviderAnnouncer announcer) {
        this.signedIn = signedIn;
        this.providers = providers;
        this.announcer = announcer;
    }

    @Override
    public void remove(RemoveHelperRequest request) {
        Provider provider = signedIn.providerOf(request.signInProvider(), request.signInSubject());
        provider.removeHelper(new PersonId(request.personId()));
        providers.save(provider);
        announcer.termsChanged(provider);
    }
}
