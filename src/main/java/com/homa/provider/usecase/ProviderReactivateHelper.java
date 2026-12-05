package com.homa.provider.usecase;

import com.homa.provider.domain.PersonId;
import com.homa.provider.domain.Provider;
import com.homa.provider.usecase.dto.ReactivateHelperRequest;
import com.homa.provider.usecase.port.in.HelperReactivator;
import com.homa.provider.usecase.port.out.ProviderRepository;

/** The provider reactivates a helper who is back (TEAM-3). */
public final class ProviderReactivateHelper implements HelperReactivator {

    private final SignedInProviders signedIn;
    private final ProviderRepository providers;
    private final ProviderAnnouncer announcer;

    public ProviderReactivateHelper(SignedInProviders signedIn, ProviderRepository providers, ProviderAnnouncer announcer) {
        this.signedIn = signedIn;
        this.providers = providers;
        this.announcer = announcer;
    }

    @Override
    public void reactivate(ReactivateHelperRequest request) {
        Provider provider = signedIn.providerOf(request.signInProvider(), request.signInSubject());
        provider.reactivateHelper(new PersonId(request.personId()));
        providers.save(provider);
        announcer.termsChanged(provider);
    }
}
