package com.homa.provider.usecase;

import com.homa.provider.domain.Provider;
import com.homa.provider.usecase.dto.JoinAsHelperRequest;
import com.homa.provider.usecase.port.in.OwnerHelperJoiner;
import com.homa.provider.usecase.port.out.ProviderRepository;

/** The owner also works as a helper in their own team (TEAM-2). */
public final class OwnerJoinAsHelper implements OwnerHelperJoiner {

    private final SignedInOwners owners;
    private final ProviderRepository providers;
    private final ProviderAnnouncer announcer;

    public OwnerJoinAsHelper(SignedInOwners owners, ProviderRepository providers, ProviderAnnouncer announcer) {
        this.owners = owners;
        this.providers = providers;
        this.announcer = announcer;
    }

    @Override
    public void join(JoinAsHelperRequest request) {
        Provider provider = owners.providerOf(request.signInProvider(), request.signInSubject());
        provider.ownerJoinsAsHelper();
        providers.save(provider);
        announcer.termsChanged(provider);
    }
}
