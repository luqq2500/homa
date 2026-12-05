package com.homa.provider.usecase;

import com.homa.provider.domain.PersonId;
import com.homa.provider.domain.Provider;
import com.homa.provider.usecase.dto.DeactivateHelperRequest;
import com.homa.provider.usecase.port.in.HelperDeactivator;
import com.homa.provider.usecase.port.out.ProviderRepository;

/** The provider deactivates a helper, for example on leave. Only active helpers can be sent to jobs (TEAM-3). */
public final class ProviderDeactivateHelper implements HelperDeactivator {

    private final SignedInProviders signedIn;
    private final ProviderRepository providers;
    private final ProviderAnnouncer announcer;

    public ProviderDeactivateHelper(SignedInProviders signedIn, ProviderRepository providers, ProviderAnnouncer announcer) {
        this.signedIn = signedIn;
        this.providers = providers;
        this.announcer = announcer;
    }

    @Override
    public void deactivate(DeactivateHelperRequest request) {
        Provider provider = signedIn.providerOf(request.signInProvider(), request.signInSubject());
        provider.deactivateHelper(new PersonId(request.personId()));
        providers.save(provider);
        announcer.termsChanged(provider);
    }
}
