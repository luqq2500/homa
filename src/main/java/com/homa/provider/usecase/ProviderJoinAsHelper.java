package com.homa.provider.usecase;

import com.homa.provider.domain.Provider;
import com.homa.provider.usecase.dto.JoinAsHelperRequest;
import com.homa.provider.usecase.port.in.ProviderHelperJoiner;
import com.homa.provider.usecase.port.out.ProviderRepository;

/** The provider also works as a helper in their own team (TEAM-2). */
public final class ProviderJoinAsHelper implements ProviderHelperJoiner {

    private final SignedInProviders signedIn;
    private final ProviderRepository providers;
    private final ProviderAnnouncer announcer;

    public ProviderJoinAsHelper(SignedInProviders signedIn, ProviderRepository providers, ProviderAnnouncer announcer) {
        this.signedIn = signedIn;
        this.providers = providers;
        this.announcer = announcer;
    }

    @Override
    public void join(JoinAsHelperRequest request) {
        Provider provider = signedIn.providerOf(request.signInProvider(), request.signInSubject());
        provider.providerJoinsAsHelper();
        providers.save(provider);
        announcer.termsChanged(provider);
    }
}
