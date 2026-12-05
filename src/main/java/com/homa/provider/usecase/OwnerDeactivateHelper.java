package com.homa.provider.usecase;

import com.homa.provider.domain.PersonId;
import com.homa.provider.domain.Provider;
import com.homa.provider.usecase.dto.DeactivateHelperRequest;
import com.homa.provider.usecase.port.in.HelperDeactivator;
import com.homa.provider.usecase.port.out.ProviderRepository;

/** The owner deactivates a helper, for example on leave. Only active helpers can be sent to jobs (TEAM-3). */
public final class OwnerDeactivateHelper implements HelperDeactivator {

    private final SignedInOwners owners;
    private final ProviderRepository providers;
    private final ProviderAnnouncer announcer;

    public OwnerDeactivateHelper(SignedInOwners owners, ProviderRepository providers, ProviderAnnouncer announcer) {
        this.owners = owners;
        this.providers = providers;
        this.announcer = announcer;
    }

    @Override
    public void deactivate(DeactivateHelperRequest request) {
        Provider provider = owners.providerOf(request.signInProvider(), request.signInSubject());
        provider.deactivateHelper(new PersonId(request.personId()));
        providers.save(provider);
        announcer.termsChanged(provider);
    }
}
