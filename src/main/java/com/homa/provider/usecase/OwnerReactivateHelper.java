package com.homa.provider.usecase;

import com.homa.provider.domain.PersonId;
import com.homa.provider.domain.Provider;
import com.homa.provider.usecase.dto.ReactivateHelperRequest;
import com.homa.provider.usecase.port.in.HelperReactivator;
import com.homa.provider.usecase.port.out.ProviderRepository;

/** The owner reactivates a helper who is back (TEAM-3). */
public final class OwnerReactivateHelper implements HelperReactivator {

    private final SignedInOwners owners;
    private final ProviderRepository providers;
    private final ProviderAnnouncer announcer;

    public OwnerReactivateHelper(SignedInOwners owners, ProviderRepository providers, ProviderAnnouncer announcer) {
        this.owners = owners;
        this.providers = providers;
        this.announcer = announcer;
    }

    @Override
    public void reactivate(ReactivateHelperRequest request) {
        Provider provider = owners.providerOf(request.signInProvider(), request.signInSubject());
        provider.reactivateHelper(new PersonId(request.personId()));
        providers.save(provider);
        announcer.termsChanged(provider);
    }
}
