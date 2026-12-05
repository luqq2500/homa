package com.homa.provider.usecase;

import com.homa.provider.domain.Person;
import com.homa.provider.domain.Provider;
import com.homa.provider.usecase.dto.AddHelperRequest;
import com.homa.provider.usecase.dto.AddHelperResponse;
import com.homa.provider.usecase.port.in.HelperAdder;
import com.homa.provider.usecase.port.out.ProviderRepository;

/** The provider adds a helper, who is verified on the provider's phone and agrees to the privacy notice there (TEAM-1). */
public final class ProviderAddHelper implements HelperAdder {

    private final SignedInProviders signedIn;
    private final PersonVerifier personVerifier;
    private final ProviderRepository providers;
    private final ProviderAnnouncer announcer;

    public ProviderAddHelper(
            SignedInProviders signedIn,
            PersonVerifier personVerifier,
            ProviderRepository providers,
            ProviderAnnouncer announcer) {
        this.signedIn = signedIn;
        this.personVerifier = personVerifier;
        this.providers = providers;
        this.announcer = announcer;
    }

    @Override
    public AddHelperResponse add(AddHelperRequest request) {
        Provider provider = signedIn.providerOf(request.signInProvider(), request.signInSubject());
        Person helper = personVerifier.verify(request.verificationId());
        provider.addHelper(helper.id());
        providers.save(provider);
        announcer.termsChanged(provider);
        return new AddHelperResponse(helper.id().value(), helper.name());
    }
}
