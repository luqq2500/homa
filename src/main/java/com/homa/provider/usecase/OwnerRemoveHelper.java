package com.homa.provider.usecase;

import com.homa.provider.domain.PersonId;
import com.homa.provider.domain.Provider;
import com.homa.provider.usecase.dto.RemoveHelperRequest;
import com.homa.provider.usecase.port.in.HelperRemover;
import com.homa.provider.usecase.port.out.ProviderRepository;

/** The owner removes a helper who no longer works for the provider (TEAM-4). */
public final class OwnerRemoveHelper implements HelperRemover {

    private final SignedInOwners owners;
    private final ProviderRepository providers;
    private final ProviderAnnouncer announcer;

    public OwnerRemoveHelper(SignedInOwners owners, ProviderRepository providers, ProviderAnnouncer announcer) {
        this.owners = owners;
        this.providers = providers;
        this.announcer = announcer;
    }

    @Override
    public void remove(RemoveHelperRequest request) {
        Provider provider = owners.providerOf(request.signInProvider(), request.signInSubject());
        provider.removeHelper(new PersonId(request.personId()));
        providers.save(provider);
        announcer.termsChanged(provider);
    }
}
